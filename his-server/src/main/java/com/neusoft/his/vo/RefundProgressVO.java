package com.neusoft.his.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * P1-A 退费进度（纯教学模拟）。stage: PROCESSING_SIMULATED / ARRIVED_SIMULATED / EXCEPTION_REVIEW。
 * remainingSeconds 为距离预计最迟到账时间的服务端倒计时；已到账或异常复核时为0。
 */
public record RefundProgressVO(Long settlementId, String settlementNo, String refundedAmount, String paymentMethod,
                               String settlementStatus, String refundedAt, String expectedArrivalAt,
                               String simulatedArrivalAt, String stage, long remainingSeconds, boolean simulated,
                               boolean withinTwentyFourHours, boolean actualFundsMoved,
                               RefundExceptionVO openException, List<RefundTimelineStepVO> timeline) {
}
