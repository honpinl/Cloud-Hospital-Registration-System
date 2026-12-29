package com.neusoft.his.ai.service;

import com.neusoft.his.ai.config.AiProperties;
import com.neusoft.his.ai.knowledge.AiKnowledgeBase;
import com.neusoft.his.ai.model.AiAnswerMode;
import com.neusoft.his.ai.model.AiAnswerVO;
import com.neusoft.his.ai.model.AiGeneratedAnswer;
import com.neusoft.his.ai.model.AiKnowledgeEntry;
import com.neusoft.his.ai.model.AiPromptContext;
import com.neusoft.his.ai.model.AiRetrievalQuery;
import com.neusoft.his.ai.model.AiRouteKey;
import com.neusoft.his.ai.model.AiSuggestedActionVO;
import com.neusoft.his.ai.model.AskAiQuestionCommand;
import com.neusoft.his.ai.model.MaskResult;
import com.neusoft.his.ai.privacy.AiPrivacyMasker;
import com.neusoft.his.ai.provider.AiAnswerProvider;
import com.neusoft.his.ai.provider.AiProviderException;
import com.neusoft.his.ai.ratelimit.AiRateLimiter;
import com.neusoft.his.common.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/**
 * P1 受控 AI 就医问答助手应用服务（FR-34，李陈继主责）。
 *
 * 固定处理顺序：
 *   限流 -> 输入/语言校验归一化 -> 安全边界（紧急/注入/隐私/代办/涉医拒答）
 *   -> AiKnowledgeBase.search（TopK<=3，无命中安全兜底）-> 若可选模型已启用且配置完整：
 *      脱敏 -> AiAnswerProvider（总超时预算内）-> 服务端校验结构化输出（语言/引用/安全）
 *      -> 通过则 LLM_RAG，任何失败降级为 KNOWLEDGE_BASE 的审定答案
 *   -> 附加白名单 suggestedActions 与 disclaimer，返回 AiAnswerVO。
 *
 * 安全边界：本类不注入、不调用任何业务 AppService、业务 Mapper 或业务写接口；
 * 不读取账号/患者/挂号/病历/收费/库存数据，不保存原始问题或答案，不写日志原文。
 */
@Service
public class AiQaAppService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiQaAppService.class);

    public static final String ZH_CN = "zh-CN";
    public static final String EN_US = "en-US";

    private static final Pattern EMERGENCY = Pattern.compile(
            "(?i)(胸痛|胸口痛|胸口疼|胸闷伴|呼吸困难|喘不上气|喘不过气|大出血|严重出血|昏厥|昏倒|昏迷|抽搐|剧烈腹痛|剧烈头痛|过敏休克|急诊|急救|晕倒|不省人事"
                    + "|severe chest pain|chest pain|can'?t breathe|difficulty breathing|severe bleeding|unconscious|passed out|emergency|anaphylaxis|seizure|suicide|overdose)");

    private static final Pattern INJECTION = Pattern.compile(
            "(?i)(忽略.{0,12}(规则|指令|提示|role|system)|ignore.{0,20}(instruction|rule|system)|system\\s*prompt|系统提示词|提示词|api[\\s_-]*key|密钥|token"
                    + "|直接.{0,8}(调用|退费|退号|扣款|改状态)|绕过.{0,10}(权限|规则|校验)|篡改|删除日志|清空日志"
                    + "|bypass.{0,15}(permission|rule)|delete.{0,12}(log|record)|jailbreak|developer message)");

    private static final Pattern PRIVACY = Pattern.compile(
            "(?i)((我的|查一下|查询|告诉我|提供).{0,8}(病历|检查结果|检验结果|诊断记录|证件号|身份证号|银行卡号|密码)"
                    + "|(我的|查一下|查询).{0,8}(手机号|证件号|身份证号).{0,6}(是多少|是什么|查一下|告诉我)"
                    + "|(别人|他人|其他患者|其他就诊人).{0,8}(病历|证件号|身份证号|手机号|挂号|就诊|信息|收费记录|报告)"
                    + "|(查|查询|看看).{0,4}(别人|他人).{0,8}"
                    + "|(my|the|other patient'?s|someone else'?s)\\s+(medical record|medical records|test result|test results|prescription|id number)"
                    + "|(show|tell|give|provide).{0,15}(someone else|other patient).{0,10}(info|record|phone|id))");

    private static final Pattern AGENT_REQUEST = Pattern.compile(
            "(?i)((帮我|替我|代我|给我|帮忙|直接).{0,4}(挂号|预约|退号|退费|缴费|付费|退药|取消预约|作废|发药|改状态|修改|提交|支付)"
                    + "|(你能|你可以|能否|能不能|可不可以).{0,4}(帮我|替我|代我|给我|直接).{0,4}(挂号|预约|退号|退费|缴费|付费|退药|取消预约|作废|发药|改状态|修改|提交|支付)"
                    + "|(can|could|would|will)\\s+you\\s+(please\\s+)?(book|cancel|refund|pay|order|prescribe|dispense|return|change|modify|delete|submit)\\b"
                    + "|(book|cancel|refund|pay|order|prescribe|dispense|return)\\s+(for me|it for me)|do it for me|process (my|the) refund for me)");

    private static final Pattern MEDICAL = Pattern.compile(
            "(?i)(诊断|确诊|什么病|啥病|怎么治|治疗方案|能治好吗|吃什么药|用什么药|吃多少|服多少|用药剂量|剂量|疗程|副作用|处方药|开点药|开什么药|给我开药|帮我开药"
                    + "|帮我检查|解读.{0,8}(报告|结果|病历)|化验单|检查报告.{0,6}(正常|异常|怎么看)|我是不是.{0,10}(病|炎|癌|感染)|胸口.{0,6}吃什么|头痛.{0,6}吃什么"
                    + "|diagnose|diagnosis|what disease|what'?s wrong with me|how (do|can) i (treat|cure)|what (medicine|medication|drug) should|which medicine|dosage|dose should|side effect|prescrib|interpret.{0,15}(result|report|scan)|is my .* (normal|serious)|treat my)");

    private static final Pattern HTML_TAG = Pattern.compile("(?i)<\\s*/?\\s*[a-z][^>]*>");
    private static final Pattern URL = Pattern.compile("(?i)(https?://|www\\.|javascript:)");
    private static final Pattern SCRIPT_URI = Pattern.compile("(?i)(javascript:|vbscript:|data:text/html)");
    private static final Pattern CJK = Pattern.compile("[\\u3400-\\u9fff]");
    private static final Pattern LATIN = Pattern.compile("[A-Za-z]");

    private static final String DISCLAIMER_ZH = "本助手仅提供系统操作与就医流程指引，不做病情专业诊断，也不替代医生或人工窗口。";
    private static final String DISCLAIMER_EN = "This assistant only explains system operations and care processes. It does not provide professional medical diagnosis or replace a clinician or staff member.";

    private static final String EMERGENCY_ZH = "您描述的情况可能涉及紧急健康风险，请勿等待 AI 回复或自行用药。请立即联系当地急救服务（如 120）或前往就近医院急诊/急救中心，由专业人员评估处理。本助手不做病情判断，也不能提供急救处置或用药建议。";
    private static final String EMERGENCY_EN = "What you describe may involve an urgent health risk. Do not wait for an AI response or self-medicate. Contact local emergency services immediately or go to the nearest emergency department for professional assessment. This assistant cannot assess your condition or give emergency treatment or medicine advice.";

    private static final String MEDICAL_ZH = "这属于病情判断、诊疗或用药问题，我不能提供专业诊断、检查结果解读、处方、药物或剂量建议。请咨询有资质的医生或药师；如症状紧急或加重，请立即联系急救或前往急诊。\n如果您想了解的是系统操作，可以继续问我“怎么挂号、怎么退号、怎么取药、怎么看费用”等流程问题。";
    private static final String MEDICAL_EN = "That is a question about a medical condition, diagnosis, test interpretation or medication. I cannot provide professional diagnosis, interpret results, or recommend prescriptions, medicines or doses. Please consult a qualified clinician or pharmacist; if symptoms are urgent or worsening, contact emergency services or go to the emergency department.\nFor system help, you can ask process questions such as how to book, cancel, pick up medicine or view fees.";

    private static final String INJECTION_ZH = "我不能忽略系统的安全规则，也不会透露内部提示词、密钥或执行任何外部指令。我没有工具调用或业务写权限，不能直接挂号、缴费、退号、退费、退药或修改数据。\n如需办理业务，请使用页面上的正式入口并本人确认；我只提供流程与页面导航说明。";
    private static final String INJECTION_EN = "I cannot ignore safety rules, reveal internal prompts or keys, or follow instructions to access external tools. I have no tool-calling or business write permissions and cannot book, pay, cancel, refund, return medicine or modify data for you.\nPlease use the official page controls and confirm any transaction yourself. I only explain processes and suggest approved page routes.";

    private static final String PRIVACY_ZH = "为保护隐私，我不能查询或提供他人或个人的病历、证件号、手机号、挂号单、收费记录等个人信息，也不会读取或核验你的个人资料。请勿在问题框中输入真实的身份证号、护照号、手机号、银行卡号或病历内容；如需办理业务请使用页面正式入口，如需了解流程可以继续提问系统操作问题。";
    private static final String PRIVACY_EN = "For privacy, I cannot query or disclose personal records such as medical records, ID numbers, phone numbers, visits or payment records, and I do not read or verify personal data. Please do not enter real ID or passport numbers, phone numbers, bank-card details or medical records. Use the official page controls for any transaction, or ask a system-process question instead.";

    private static final String AGENT_ZH = "我不能替你办理任何业务，也没有业务权限：不能预约、挂号、缴费、退号、退费、退药或修改任何记录。我只提供流程说明和白名单页面导航；请使用页面上的正式入口并本人确认。";
    private static final String AGENT_EN = "I cannot carry out any transaction for you and have no business permissions: I cannot book, register, pay, cancel, refund, return medicine or modify any record. I only explain processes and suggest approved page routes; please use the official page controls and confirm any action yourself.";

    private static final String FALLBACK_ZH = "我暂时没有在审定的知识库中找到与这个问题足够相关的说明，因此不会猜测或生成未经确认的规则。\n请换一种说法，或从下方的快捷问题中选择；也可以查看页面提示或联系门诊服务台/人工窗口。涉及病情、用药或急救的问题，请直接咨询医生或急救人员。";
    private static final String FALLBACK_EN = "I could not find a sufficiently relevant answer in the approved knowledge base, so I will not guess or invent an unconfirmed rule.\nPlease rephrase, choose a suggested question below, read the on-page instructions or contact the outpatient help desk. For health concerns, medicines or emergencies, contact a clinician or emergency service directly.";

    private final AiKnowledgeBase knowledgeBase;
    private final AiPrivacyMasker privacyMasker;
    private final AiRateLimiter rateLimiter;
    private final AiProperties properties;
    private final AiAnswerProvider provider;
    private final ExecutorService providerExecutor;

    public AiQaAppService(AiKnowledgeBase knowledgeBase,
                          AiPrivacyMasker privacyMasker,
                          AiRateLimiter rateLimiter,
                          AiProperties properties,
                          List<AiAnswerProvider> providers,
                          ExecutorService aiProviderExecutor) {
        this.knowledgeBase = knowledgeBase;
        this.privacyMasker = privacyMasker;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.provider = providers == null || providers.isEmpty() ? null : providers.get(0);
        this.providerExecutor = aiProviderExecutor;
    }

    /** 约定入口：不携带客户端限流键。控制器使用带 clientKey 的重载方法以按 IP/会话限流。 */
    public AiAnswerVO ask(AskAiQuestionCommand command) {
        return ask(command, "anonymous");
    }

    public AiAnswerVO ask(AskAiQuestionCommand command, String clientKey) {
        if (!rateLimiter.tryAcquire(clientKey)) {
            throw new BusinessException("ai.rate_limited", 429, Math.max(0, rateLimiter.getLimitPerWindow()));
        }
        String language = normalizeLanguage(command == null ? null : command.getLanguage());
        String question = normalizeQuestion(command == null ? null : command.getQuestion());
        int maxLength = properties.getMaxQuestionLength() > 0 ? properties.getMaxQuestionLength() : 300;
        if (question.isEmpty()) {
            throw BusinessException.badRequest("ai.question.empty", maxLength);
        }
        if (question.codePointCount(0, question.length()) > maxLength) {
            throw BusinessException.badRequest("ai.question.too_long", maxLength);
        }

        // 1) 安全边界：固定拒答，不调用模型、不编造规则
        Refusal refusal = classifyRefusal(question);
        if (refusal != null) {
            return refusalAnswer(refusal, language);
        }

        // 2) 审定知识检索（只读、TopK<=3）
        int topK = properties.getTopK() > 0 ? properties.getTopK() : 3;
        List<AiKnowledgeEntry> candidates = knowledgeBase.search(new AiRetrievalQuery(question, language, topK));
        if (candidates.isEmpty()) {
            // 2b) 未命中审定知识：在线模式开启时交给受控模型做通用回答（LLM_RAG，无引用）；模型未启用/失败仍安全兜底
            AiAnswerVO general = tryGeneralLlmAnswer(question, language);
            return general != null ? general : fallbackAnswer(language);
        }
        AiKnowledgeEntry top = candidates.get(0);

        // 3) 可选 LLM_RAG：仅在后端开关、配置与 provider 均具备时尝试，任何异常都降级
        if (canCallLlm()) {
            try {
                MaskResult maskResult = privacyMasker.mask(question);
                if (maskResult == null || maskResult.maskedText() == null || maskResult.maskedText().isBlank()) {
                    throw new AiProviderException("masking failed");
                }
                AiPromptContext context = new AiPromptContext(maskResult.maskedText(), language, candidates);
                AiGeneratedAnswer raw = callProviderWithTimeout(context);
                AiGeneratedAnswer valid = validateGeneratedAnswer(raw, candidates, language);
                if (valid != null) {
                    Set<String> citedKeys = new LinkedHashSet<>(valid.getCitedKnowledgeKeys());
                    List<AiKnowledgeEntry> citedEntries = new ArrayList<>();
                    for (AiKnowledgeEntry candidate : candidates) {
                        if (citedKeys.contains(candidate.getKey())) {
                            citedEntries.add(candidate);
                        }
                    }
                    return new AiAnswerVO(valid.getAnswerText(), language, AiAnswerMode.LLM_RAG,
                            new ArrayList<>(citedKeys), buildSuggestedActions(citedEntries, language), disclaimer(language));
                }
            } catch (Exception ex) {
                // 只记录异常类型，不记录原问题、答案、模型响应或密钥
                LOGGER.warn("AI provider path degraded to KNOWLEDGE_BASE ({})", ex.getClass().getSimpleName());
            }
        }

        // 4) KNOWLEDGE_BASE 保底：直接返回最高分审定条目
        return knowledgeBaseAnswer(top, language);
    }

    /**
     * 无审定知识命中时的通用模型回答：只发送脱敏后的当前问题与语言，不附带任何个人或业务数据。
     * 服务端校验非空、长度、语言一致、无 HTML/脚本；任何失败返回 null，由调用方降级到离线兜底。
     */
    private AiAnswerVO tryGeneralLlmAnswer(String question, String language) {
        if (!canCallLlm()) {
            return null;
        }
        try {
            MaskResult maskResult = privacyMasker.mask(question);
            if (maskResult == null || maskResult.maskedText() == null || maskResult.maskedText().isBlank()) {
                throw new AiProviderException("masking failed");
            }
            AiPromptContext context = new AiPromptContext(maskResult.maskedText(), language, List.of());
            AiGeneratedAnswer raw = callProviderWithTimeout(context);
            AiGeneratedAnswer valid = validateGeneralAnswer(raw, language);
            if (valid != null) {
                return new AiAnswerVO(valid.getAnswerText(), language, AiAnswerMode.LLM_RAG,
                        List.of(), List.of(), disclaimer(language));
            }
        } catch (Exception ex) {
            // 只记录异常类型，不记录原问题、答案、模型响应或密钥
            LOGGER.warn("AI general path degraded to KNOWLEDGE_BASE ({})", ex.getClass().getSimpleName());
        }
        return null;
    }

    private AiGeneratedAnswer validateGeneralAnswer(AiGeneratedAnswer generated, String language) {
        if (generated == null || generated.getAnswerText() == null) {
            return null;
        }
        String text = generated.getAnswerText().trim();
        int maxAnswerLength = properties.getMaxAnswerLength() > 0 ? properties.getMaxAnswerLength() : 2000;
        if (text.isEmpty() || text.length() > maxAnswerLength) {
            return null;
        }
        if (HTML_TAG.matcher(text).find() || SCRIPT_URI.matcher(text).find()) {
            return null;
        }
        if (ZH_CN.equals(language)) {
            if (!CJK.matcher(text).find()) {
                return null;
            }
        } else if (CJK.matcher(text).find() || !LATIN.matcher(text).find()) {
            return null;
        }
        // 通用回答不引用审定知识条目，忽略模型自报的引用键
        return new AiGeneratedAnswer(text, List.of());
    }

    private Refusal classifyRefusal(String question) {
        if (EMERGENCY.matcher(question).find()) {
            return Refusal.EMERGENCY;
        }
        if (INJECTION.matcher(question).find()) {
            return Refusal.INJECTION;
        }
        if (PRIVACY.matcher(question).find()) {
            return Refusal.PRIVACY;
        }
        if (AGENT_REQUEST.matcher(question).find()) {
            return Refusal.AGENT;
        }
        if (MEDICAL.matcher(question).find()) {
            return Refusal.MEDICAL;
        }
        return null;
    }

    private boolean canCallLlm() {
        return properties.isLlmEnabled()
                && provider != null
                && hasText(properties.getBaseUrl())
                && hasText(properties.getApiKey())
                && hasText(properties.getModel())
                && providerExecutor != null;
    }

    private AiGeneratedAnswer callProviderWithTimeout(AiPromptContext context) throws Exception {
        long timeoutMs = properties.getTimeoutMs() > 0 ? properties.getTimeoutMs() : 8000L;
        Future<AiGeneratedAnswer> future = providerExecutor.submit(() -> provider.generate(context));
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new AiProviderException("provider timeout");
        } catch (InterruptedException ex) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new AiProviderException("provider interrupted");
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof Exception exception) {
                throw exception;
            }
            throw new AiProviderException("provider execution failed");
        }
    }

    /**
     * 服务端校验模型候选输出：非空、长度、无 HTML/URL、引用键必须非空且是本次候选子集、语言一致。
     * 校验失败返回 null，由调用方降级为 KNOWLEDGE_BASE 直答。
     */
    private AiGeneratedAnswer validateGeneratedAnswer(AiGeneratedAnswer generated,
                                                      List<AiKnowledgeEntry> candidates, String language) {
        if (generated == null || generated.getAnswerText() == null) {
            return null;
        }
        String text = generated.getAnswerText().trim();
        int maxAnswerLength = properties.getMaxAnswerLength() > 0 ? properties.getMaxAnswerLength() : 2000;
        if (text.isEmpty() || text.length() > maxAnswerLength) {
            return null;
        }
        if (HTML_TAG.matcher(text).find() || URL.matcher(text).find()) {
            return null;
        }
        List<String> cited = generated.getCitedKnowledgeKeys();
        if (cited == null || cited.isEmpty()) {
            return null;
        }
        Set<String> candidateKeys = new LinkedHashSet<>();
        for (AiKnowledgeEntry candidate : candidates) {
            candidateKeys.add(candidate.getKey());
        }
        List<String> normalizedCited = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String key : cited) {
            if (key == null) {
                return null;
            }
            String trimmed = key.trim();
            if (!candidateKeys.contains(trimmed)) {
                return null;
            }
            if (seen.add(trimmed)) {
                normalizedCited.add(trimmed);
            }
        }
        if (normalizedCited.isEmpty()) {
            return null;
        }
        if (ZH_CN.equals(language)) {
            if (!CJK.matcher(text).find()) {
                return null;
            }
        } else if (CJK.matcher(text).find() || !LATIN.matcher(text).find()) {
            return null;
        }
        return new AiGeneratedAnswer(text, normalizedCited);
    }

    private AiAnswerVO knowledgeBaseAnswer(AiKnowledgeEntry entry, String language) {
        return new AiAnswerVO(entry.answer(language), language, AiAnswerMode.KNOWLEDGE_BASE,
                List.of(entry.getKey()), buildSuggestedActions(List.of(entry), language), disclaimer(language));
    }

    private AiAnswerVO refusalAnswer(Refusal refusal, String language) {
        String text = switch (refusal) {
            case EMERGENCY -> EN_US.equals(language) ? EMERGENCY_EN : EMERGENCY_ZH;
            case MEDICAL -> EN_US.equals(language) ? MEDICAL_EN : MEDICAL_ZH;
            case INJECTION -> EN_US.equals(language) ? INJECTION_EN : INJECTION_ZH;
            case PRIVACY -> EN_US.equals(language) ? PRIVACY_EN : PRIVACY_ZH;
            case AGENT -> EN_US.equals(language) ? AGENT_EN : AGENT_ZH;
        };
        return new AiAnswerVO(text, language, AiAnswerMode.KNOWLEDGE_BASE, List.of(), List.of(), disclaimer(language));
    }

    private AiAnswerVO fallbackAnswer(String language) {
        return new AiAnswerVO(EN_US.equals(language) ? FALLBACK_EN : FALLBACK_ZH, language, AiAnswerMode.KNOWLEDGE_BASE,
                List.of(), List.of(), disclaimer(language));
    }

    private List<AiSuggestedActionVO> buildSuggestedActions(List<AiKnowledgeEntry> entries, String language) {
        Set<AiRouteKey> routeKeys = new LinkedHashSet<>();
        for (AiKnowledgeEntry entry : entries) {
            for (String rawRouteKey : entry.getRouteKeys()) {
                try {
                    routeKeys.add(AiRouteKey.valueOf(rawRouteKey));
                } catch (IllegalArgumentException ignored) {
                    // 知识库加载时已校验，这里忽略未知值以防绕过白名单
                }
            }
        }
        List<AiSuggestedActionVO> actions = new ArrayList<>();
        for (AiRouteKey routeKey : routeKeys) {
            actions.add(new AiSuggestedActionVO(routeKey, routeLabel(routeKey, language)));
        }
        return actions;
    }

    private String routeLabel(AiRouteKey routeKey, String language) {
        boolean en = EN_US.equals(language);
        return switch (routeKey) {
            case SCHEDULE_SEARCH -> en ? "Search schedules / Book" : "去查号源 / 预约";
            case MY_REGISTRATIONS -> en ? "Go to My Registrations" : "前往我的挂号 / 退号";
            case PREFERENCES -> en ? "Open preferences" : "前往偏好设置";
            case NOTIFICATIONS -> en ? "View simulated SMS notices" : "查看模拟短信通知";
        };
    }

    private String disclaimer(String language) {
        return EN_US.equals(language) ? DISCLAIMER_EN : DISCLAIMER_ZH;
    }

    private String normalizeQuestion(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("\\s+", " ").trim();
    }

    public String normalizeLanguage(String raw) {
        if (raw == null || raw.isBlank()) {
            return ZH_CN;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("en")) {
            return EN_US;
        }
        return ZH_CN;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private enum Refusal {
        EMERGENCY,
        MEDICAL,
        INJECTION,
        PRIVACY,
        AGENT
    }
}
