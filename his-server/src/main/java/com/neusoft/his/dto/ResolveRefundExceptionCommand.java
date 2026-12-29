package com.neusoft.his.dto;

/** reviewResult: CONFIRMED_ARRIVED（确认模拟到账）或 KEEP_PROCESSING（维持处理中）。 */
public record ResolveRefundExceptionCommand(String reviewResult, String reviewNote) {
}
