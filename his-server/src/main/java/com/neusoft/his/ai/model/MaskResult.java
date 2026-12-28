package com.neusoft.his.ai.model;

/** 脱敏结果：maskedText 用于可选模型外发；原问题不保留在任何持久化位置。 */
public record MaskResult(String maskedText, int maskedCount) {
}
