package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.TechOrderStatus;
import com.neusoft.his.common.enums.TechOrderType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TechOrderDomainTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 27, 9, 0);
    private static final LocalDateTime T1 = T0.plusMinutes(5);

    private TechOrder order(TechOrderStatus status) {
        TechOrder order = new TechOrder();
        order.setId(1L);
        order.setOrderNo("TO-20261227-0001");
        order.setRegistrationId(1001L);
        order.setPrescribingDoctorId(3L);
        order.setExecutingDepartmentId(4L);
        order.setTechType(TechOrderType.CHECK);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("120.00"));
        order.setSelectedPaymentMethod(PaymentMethod.SIMULATED_CASH);
        order.setSelectedBy(3L);
        order.setSelectedAt(T0);
        order.setCreatedAt(T0);
        order.setUpdatedAt(T0);
        return order;
    }

    private String keyOf(Throwable ex) {
        return ((BusinessException) ex).getMessageKey();
    }

    @Test
    void markPaidMovesWaitPayToWaitExecuteOnly() {
        TechOrder order = order(TechOrderStatus.WAIT_PAY);
        order.markPaid(T1);
        assertThat(order.getStatus()).isEqualTo(TechOrderStatus.WAIT_EXECUTE);
        assertThat(order.getUpdatedAt()).isEqualTo(T1);

        assertThatThrownBy(() -> order.markPaid(T1)).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("techOrder.pay.invalidStatus"));
        assertThatThrownBy(() -> order(TechOrderStatus.COMPLETED).markPaid(T1)).isInstanceOf(BusinessException.class);
    }

    @Test
    void voidUnpaidOnlyAllowedFromWaitPay() {
        TechOrder order = order(TechOrderStatus.WAIT_PAY);
        order.voidUnpaid(3L, T1);
        assertThat(order.getStatus()).isEqualTo(TechOrderStatus.VOIDED);
        assertThat(order.getVoidedAt()).isEqualTo(T1);
        assertThat(order.getVoidedBy()).isEqualTo(3L);
        assertThatThrownBy(() -> order.voidUnpaid(3L, T1)).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("techOrder.void.invalidStatus"));
        assertThatThrownBy(() -> order(TechOrderStatus.WAIT_EXECUTE).voidUnpaid(3L, T1)).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("techOrder.void.invalidStatus"));
        assertThatThrownBy(() -> order(TechOrderStatus.WAIT_PAY).voidUnpaid(4L, T1)).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("techOrder.void.notPrescribingDoctor"));
    }

    @Test
    void startExecutionRecordsFactWithoutChangingStatusAndCannotRepeat() {
        TechOrder order = order(TechOrderStatus.WAIT_EXECUTE);
        order.startExecution(4L, T1);
        assertThat(order.getStatus()).isEqualTo(TechOrderStatus.WAIT_EXECUTE);
        assertThat(order.getStartedAt()).isEqualTo(T1);
        assertThat(order.getStartedBy()).isEqualTo(4L);
        assertThat(order.isStarted()).isTrue();

        assertThatThrownBy(() -> order.startExecution(4L, T1.plusMinutes(1)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.order.already_started"));
        assertThatThrownBy(() -> order(TechOrderStatus.WAIT_PAY).startExecution(4L, T1))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.order.invalid_state"));
    }

    @Test
    void savingDraftDoesNotChangeStatusOrStartedFact() {
        TechOrder order = order(TechOrderStatus.WAIT_EXECUTE);
        order.saveResultDraft("检查所见：未见明显异常", 4L, T1);
        assertThat(order.getStatus()).isEqualTo(TechOrderStatus.WAIT_EXECUTE);
        assertThat(order.getStartedAt()).isNull();
        assertThat(order.getResultContentDraft()).isEqualTo("检查所见：未见明显异常");
        assertThat(order.getDraftSavedAt()).isEqualTo(T1);
        assertThat(order.getDraftSavedBy()).isEqualTo(4L);
        assertThat(order.getResultContent()).isNull();

        assertThatThrownBy(() -> order(TechOrderStatus.WAIT_PAY).saveResultDraft("x", 4L, T1))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.order.invalid_state"));
        assertThatThrownBy(() -> order(TechOrderStatus.COMPLETED).saveResultDraft("x", 4L, T1))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.order.completed_readonly"));
    }

    @Test
    void completeRequiresStartedExecutionThenBecomesReadOnly() {
        TechOrder notStarted = order(TechOrderStatus.WAIT_EXECUTE);
        notStarted.saveResultDraft("检验结果：白细胞 6.8", 5L, T1);
        assertThatThrownBy(() -> notStarted.complete("检验结果：白细胞 6.8，中性粒细胞 62%", 5L, T1))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.order.not_started"));
        assertThat(notStarted.getStatus()).isEqualTo(TechOrderStatus.WAIT_EXECUTE);

        TechOrder order = order(TechOrderStatus.WAIT_EXECUTE);
        order.startExecution(4L, T1);
        order.saveResultDraft("检查所见：临时草稿", 4L, T1);
        order.complete("检查所见：未见异常\n检查结论：演示结论", 4L, T1.plusMinutes(2));
        assertThat(order.getStatus()).isEqualTo(TechOrderStatus.COMPLETED);
        assertThat(order.getResultContent()).contains("检查结论：演示结论");
        assertThat(order.getResultDoctorId()).isEqualTo(4L);
        assertThat(order.getCompletedAt()).isEqualTo(T1.plusMinutes(2));
        assertThat(order.getResultContentDraft()).isNull();
        assertThat(order.getDraftSavedAt()).isNull();

        assertThatThrownBy(() -> order.complete("again", 4L, T1.plusMinutes(3)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.order.completed_readonly"));
        assertThatThrownBy(() -> order.saveResultDraft("x", 4L, T1.plusMinutes(3)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("tech.order.completed_readonly"));
        assertThatThrownBy(() -> order.startExecution(4L, T1.plusMinutes(3)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> order.markRefunded(2L, "no", T1.plusMinutes(3)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void refundAllowedOnlyWhenWaitExecuteAndNotStarted() {
        TechOrder started = order(TechOrderStatus.WAIT_EXECUTE);
        started.startExecution(4L, T1);
        assertThatThrownBy(() -> started.markRefunded(2L, "患者放弃", T1.plusMinutes(1)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("techOrder.refund.started"));
        assertThat(started.getStatus()).isEqualTo(TechOrderStatus.WAIT_EXECUTE);

        TechOrder draftOnly = order(TechOrderStatus.WAIT_EXECUTE);
        draftOnly.saveResultDraft("检查所见：仅草稿", 4L, T1);
        draftOnly.markRefunded(2L, "患者放弃", T1.plusMinutes(1));
        assertThat(draftOnly.getStatus()).isEqualTo(TechOrderStatus.REFUNDED);
        assertThat(draftOnly.getRefundedBy()).isEqualTo(2L);
        assertThat(draftOnly.getRefundReason()).isEqualTo("患者放弃");
        assertThat(draftOnly.getResultContentDraft()).isNull();
        assertThat(draftOnly.getStartedAt()).isNull();

        assertThatThrownBy(() -> draftOnly.markRefunded(2L, "again", T1.plusMinutes(2)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("techOrder.refund.alreadyRefunded"));
        assertThatThrownBy(() -> order(TechOrderStatus.WAIT_PAY).markRefunded(2L, "x", T1))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("techOrder.refund.unpaid"));
    }

    @Test
    void cancelSettlementOnlyFromWaitPay() {
        Settlement settlement = new Settlement();
        settlement.setStatus(com.neusoft.his.common.enums.SettlementStatus.WAIT_PAY);
        settlement.cancel("医生作废未缴费申请", 3L, T1);
        assertThat(settlement.getStatus()).isEqualTo(com.neusoft.his.common.enums.SettlementStatus.CANCELLED);
        assertThat(settlement.getCancelReason()).isEqualTo("医生作废未缴费申请");
        assertThat(settlement.getCancelledBy()).isEqualTo(3L);
        assertThat(settlement.getCancelledAt()).isEqualTo(T1);
        assertThatThrownBy(() -> settlement.cancel("再次取消", 3L, T1)).isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(keyOf(ex)).isEqualTo("settlement.cancel.alreadyCancelled"));
    }
}
