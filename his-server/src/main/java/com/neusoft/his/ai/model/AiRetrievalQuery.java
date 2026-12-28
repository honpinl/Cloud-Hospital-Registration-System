package com.neusoft.his.ai.model;

/** 内部检索查询值对象；limit 最大 3（TopK）。 */
public record AiRetrievalQuery(String question, String language, int limit) {

    public AiRetrievalQuery {
        if (limit < 1 || limit > 3) {
            throw new IllegalArgumentException("limit must be between 1 and 3");
        }
        language = "en-US".equals(language) ? "en-US" : "zh-CN";
    }
}
