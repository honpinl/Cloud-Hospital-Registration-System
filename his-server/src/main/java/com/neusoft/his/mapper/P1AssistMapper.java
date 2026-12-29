package com.neusoft.his.mapper;

import com.neusoft.his.domain.RefundException;
import com.neusoft.his.domain.SmsNotification;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** P1-A 教学模拟辅助记录：站内短信、退款异常复核。 */
public interface P1AssistMapper {
    int insertSmsNotification(SmsNotification notification);
    List<SmsNotification> listSmsByAccount(@Param("patientAccountId") Long patientAccountId);
    int markSimulatedArrival(@Param("settlementId") Long settlementId, @Param("arrivedAt") LocalDateTime arrivedAt);
    int insertRefundException(RefundException exception);
    RefundException selectRefundExceptionById(@Param("id") Long id);
    RefundException selectOpenRefundException(@Param("settlementId") Long settlementId);
    List<RefundException> listRefundExceptions(@Param("status") String status);
    int resolveRefundException(@Param("id") Long id, @Param("reviewResult") String reviewResult,
                               @Param("reviewNote") String reviewNote, @Param("reviewedBy") Long reviewedBy,
                               @Param("reviewedAt") LocalDateTime reviewedAt);
}
