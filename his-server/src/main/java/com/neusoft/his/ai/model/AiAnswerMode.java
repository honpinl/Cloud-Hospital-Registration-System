package com.neusoft.his.ai.model;

/** AI 回答来源，不是业务状态。未配置、超时、校验失败统一回到 KNOWLEDGE_BASE。 */
public enum AiAnswerMode {
    KNOWLEDGE_BASE,
    LLM_RAG
}
