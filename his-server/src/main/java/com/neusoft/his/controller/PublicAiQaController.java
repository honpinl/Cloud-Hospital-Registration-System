package com.neusoft.his.controller;

import com.neusoft.his.ai.config.AiProperties;
import com.neusoft.his.ai.model.AiAnswerVO;
import com.neusoft.his.ai.model.AskAiQuestionCommand;
import com.neusoft.his.ai.service.AiQaAppService;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.LanguageContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公开 AI 就医问答入口（FR-34）：POST /api/public/ai/qa。
 * 游客与公众账号均可调用（不标注 @RequirePublic），不读取账号或病历上下文；响应严格为四字段 RestBean：
 * list=[AiAnswerVO]、totalCount=1、msg、status。失败沿用本工程约定：HTTP 200 + status=400/429。
 */
@RestController
@RequestMapping("/api/public/ai")
public class PublicAiQaController {

    private final AiQaAppService aiQaAppService;
    private final AiProperties aiProperties;

    public PublicAiQaController(AiQaAppService aiQaAppService, AiProperties aiProperties) {
        this.aiQaAppService = aiQaAppService;
        this.aiProperties = aiProperties;
    }

    @PostMapping("/qa")
    public RestBean<AiAnswerVO> ask(@RequestBody(required = false) AskAiQuestionCommand command,
                                    HttpServletRequest request) {
        if (command == null) {
            command = new AskAiQuestionCommand();
        }
        if (command.getLanguage() == null || command.getLanguage().isBlank()) {
            command.setLanguage(LanguageContext.get());
        }
        AiAnswerVO vo = aiQaAppService.ask(command, resolveClientKey(request));
        return RestBean.ok(vo, "");
    }

    private String resolveClientKey(HttpServletRequest request) {
        if (aiProperties.isTrustForwardedFor()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
        }
        return request.getRemoteAddr();
    }
}
