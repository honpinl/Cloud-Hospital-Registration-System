package com.neusoft.his.ai.knowledge;

import com.neusoft.his.ai.model.AiKnowledgeEntry;
import com.neusoft.his.ai.model.AiRetrievalQuery;
import com.neusoft.his.ai.model.AiRouteKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 只读知识库组件：从 classpath:ai/knowledge-base.json 加载版本化双语审定条目，
 * 按关键词与长度加权进行轻量 TopK 检索（最多 3 条）。
 *
 * 明确不做：不访问数据库业务表、不调用 Mapper、不训练/微调模型、不做任意网页搜索、不持久化问答。
 */
@Component
public class AiKnowledgeBase {

    public static final String RESOURCE_PATH = "ai/knowledge-base.json";
    private static final double MIN_SCORE = 1.4;
    private static final Pattern KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9_.-]{2,63}$");
    private static final Pattern CATEGORY_PATTERN = Pattern.compile("^[A-Z][A-Z0-9_]{1,31}$");

    private final String knowledgeVersion;
    private final String updatedAt;
    private final List<AiKnowledgeEntry> allEntries;
    private final List<AiKnowledgeEntry> enabledEntries;

    public AiKnowledgeBase(@Value("classpath:ai/knowledge-base.json") Resource resource) {
        ObjectMapper mapper = JsonMapper.builder().build();
        KnowledgeFile file;
        try (InputStream input = resource.getInputStream()) {
            file = mapper.readValue(input, KnowledgeFile.class);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot load AI knowledge base: " + RESOURCE_PATH, ex);
        }
        if (file == null) {
            throw new IllegalStateException("AI knowledge base is empty: " + RESOURCE_PATH);
        }
        this.knowledgeVersion = requireText(file.getKnowledgeVersion(), "knowledgeVersion");
        this.updatedAt = requireText(file.getUpdatedAt(), "updatedAt");
        if (file.getEntries() == null || file.getEntries().isEmpty()) {
            throw new IllegalStateException("AI knowledge base must contain entries");
        }
        Set<String> keys = new LinkedHashSet<>();
        List<AiKnowledgeEntry> normalized = new ArrayList<>();
        List<AiKnowledgeEntry> enabled = new ArrayList<>();
        for (AiKnowledgeEntry raw : file.getEntries()) {
            if (raw == null) {
                throw new IllegalStateException("Knowledge entry must not be null");
            }
            String key = requireText(raw.getKey(), "entry.key").trim();
            if (!KEY_PATTERN.matcher(key).matches()) {
                throw new IllegalStateException("Invalid knowledge key: " + key);
            }
            if (!keys.add(key)) {
                throw new IllegalStateException("Duplicate knowledge key: " + key);
            }
            String category = requireText(raw.getCategory(), "entry.category").trim().toUpperCase(Locale.ROOT);
            if (!CATEGORY_PATTERN.matcher(category).matches()) {
                throw new IllegalStateException("Invalid knowledge category for " + key + ": " + category);
            }
            List<String> routeKeys = normalizeRouteKeys(raw.getRouteKeys(), key);
            List<String> keywordsZh = normalizeKeywords(raw.getKeywordsZh());
            List<String> keywordsEn = normalizeKeywords(raw.getKeywordsEn());

            AiKnowledgeEntry entry = new AiKnowledgeEntry();
            entry.setKey(key);
            entry.setCategory(category);
            entry.setRouteKeys(routeKeys);
            entry.setKeywordsZh(keywordsZh);
            entry.setKeywordsEn(keywordsEn);
            entry.setEnabled(raw.isEnabled());
            if (raw.isEnabled()) {
                entry.setQuestionZh(requireText(raw.getQuestionZh(), key + ".questionZh").trim());
                entry.setQuestionEn(requireText(raw.getQuestionEn(), key + ".questionEn").trim());
                entry.setAnswerZh(requireText(raw.getAnswerZh(), key + ".answerZh").trim());
                entry.setAnswerEn(requireText(raw.getAnswerEn(), key + ".answerEn").trim());
                if (entry.getQuestionZh().length() > 300 || entry.getQuestionEn().length() > 300) {
                    throw new IllegalStateException("Knowledge question is too long: " + key);
                }
                if (entry.getAnswerZh().length() > 2000 || entry.getAnswerEn().length() > 2000) {
                    throw new IllegalStateException("Knowledge answer is too long: " + key);
                }
                if (keywordsZh.isEmpty() || keywordsEn.isEmpty()) {
                    throw new IllegalStateException("Enabled knowledge entry needs keywords in both languages: " + key);
                }
                enabled.add(entry);
            } else {
                // 停用条目仍保留原始字段用于版本追溯，但回答/问题可缺省
                entry.setQuestionZh(raw.getQuestionZh());
                entry.setQuestionEn(raw.getQuestionEn());
                entry.setAnswerZh(raw.getAnswerZh());
                entry.setAnswerEn(raw.getAnswerEn());
            }
            normalized.add(entry);
        }
        if (enabled.isEmpty()) {
            throw new IllegalStateException("AI knowledge base has no enabled entries");
        }
        this.allEntries = Collections.unmodifiableList(normalized);
        this.enabledEntries = Collections.unmodifiableList(enabled);
    }

    /**
     * 轻量关键词检索：返回得分达到阈值且启用的 TopK 条目（limit 1～3）。
     * 得分 = 命中中文关键词的 (字符数 × 1.4) 之和 + 命中英文关键词的 (字符数 × 1.0) 之和。
     */
    public List<AiKnowledgeEntry> search(AiRetrievalQuery query) {
        if (query == null || query.question() == null) {
            return List.of();
        }
        String compactQuestion = compact(query.question().toLowerCase(Locale.ROOT));
        String normalizedQuestion = query.question().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
        if (compactQuestion.isEmpty()) {
            return List.of();
        }
        List<ScoredEntry> scored = new ArrayList<>();
        for (int i = 0; i < enabledEntries.size(); i++) {
            AiKnowledgeEntry entry = enabledEntries.get(i);
            double score = 0.0d;
            for (String keyword : entry.getKeywordsZh()) {
                String k = compact(keyword);
                if (!k.isEmpty() && compactQuestion.contains(k)) {
                    score += Math.max(1.0d, k.length() * 1.4d);
                }
            }
            for (String keyword : entry.getKeywordsEn()) {
                String k = keyword.trim().toLowerCase(Locale.ROOT);
                if (!k.isEmpty() && normalizedQuestion.contains(k)) {
                    score += Math.max(1.0d, k.length());
                }
            }
            if (score >= MIN_SCORE) {
                scored.add(new ScoredEntry(entry, score, i));
            }
        }
        scored.sort(Comparator.comparingDouble(ScoredEntry::score).reversed()
                .thenComparingInt(ScoredEntry::index));
        int limit = Math.max(1, Math.min(3, query.limit()));
        List<AiKnowledgeEntry> result = new ArrayList<>();
        for (int i = 0; i < scored.size() && i < limit; i++) {
            result.add(scored.get(i).entry());
        }
        return result;
    }

    public List<AiKnowledgeEntry> enabledEntries() {
        return enabledEntries;
    }

    public List<AiKnowledgeEntry> allEntries() {
        return allEntries;
    }

    public String knowledgeVersion() {
        return knowledgeVersion;
    }

    public String updatedAt() {
        return updatedAt;
    }

    private static List<String> normalizeRouteKeys(List<String> rawRouteKeys, String key) {
        if (rawRouteKeys == null) {
            return List.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : rawRouteKeys) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String candidate = raw.trim().toUpperCase(Locale.ROOT);
            try {
                AiRouteKey.valueOf(candidate);
            } catch (IllegalArgumentException ex) {
                throw new IllegalStateException("Unknown routeKey for " + key + ": " + raw);
            }
            normalized.add(candidate);
        }
        return List.copyOf(normalized);
    }

    private static List<String> normalizeKeywords(List<String> rawKeywords) {
        if (rawKeywords == null) {
            return List.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : rawKeywords) {
            if (raw == null) {
                continue;
            }
            String value = raw.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty()) {
                normalized.add(value);
            }
        }
        return List.copyOf(normalized);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required field in AI knowledge base: " + field);
        }
        return value;
    }

    private static String compact(String text) {
        return text.replaceAll("\\s+", "");
    }

    private record ScoredEntry(AiKnowledgeEntry entry, double score, int index) {
    }

    /** JSON 文件根结构：knowledgeVersion、updatedAt、entries。 */
    public static class KnowledgeFile {
        private String knowledgeVersion;
        private String updatedAt;
        private List<AiKnowledgeEntry> entries;

        public String getKnowledgeVersion() {
            return knowledgeVersion;
        }

        public void setKnowledgeVersion(String knowledgeVersion) {
            this.knowledgeVersion = knowledgeVersion;
        }

        public String getUpdatedAt() {
            return updatedAt;
        }

        public void setUpdatedAt(String updatedAt) {
            this.updatedAt = updatedAt;
        }

        public List<AiKnowledgeEntry> getEntries() {
            return entries;
        }

        public void setEntries(List<AiKnowledgeEntry> entries) {
            this.entries = entries;
        }
    }
}
