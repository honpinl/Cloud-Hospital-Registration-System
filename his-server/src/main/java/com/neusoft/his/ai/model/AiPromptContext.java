package com.neusoft.his.ai.model;

import java.util.List;

/** 服务端内部受控模型上下文：只含脱敏后的当前问题、语言与至多 3 条审定知识，不含身份、历史或业务数据。 */
public record AiPromptContext(String maskedQuestion, String language, List<AiKnowledgeEntry> entries) {

    public AiPromptContext {
        entries = entries == null ? List.of() : List.copyOf(entries);
    }
}
