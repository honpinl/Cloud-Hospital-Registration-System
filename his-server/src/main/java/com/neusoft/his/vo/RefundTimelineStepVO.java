package com.neusoft.his.vo;

public record RefundTimelineStepVO(String code, String occurredAt, String estimatedAt, boolean completed,
                                   boolean estimated) {
}
