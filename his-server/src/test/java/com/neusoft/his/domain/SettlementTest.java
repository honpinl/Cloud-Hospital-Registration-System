package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.SettlementSourceType;
import com.neusoft.his.common.enums.SettlementStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SettlementTest {

    private Settlement settlement(SettlementSourceType type, PaymentMethod selected) {
        Settlement s = new Settlement();
        s.setId(1L);
        s.setSourceType(type);
        s.setReceivableAmount(new BigDecimal("43.00"));
        s.setPaidAmount(BigDecimal.ZERO);
        s.setRefundedAmount(BigDecimal.ZERO);
        s.setStatus(SettlementStatus.WAIT_PAY);
        s.setSelectedPaymentMethod(selected);
        return s;
    }

    @Test
    void techAndPrescriptionRequirePreselectedPaymentMethod() {
        Settlement tech = settlement(SettlementSourceType.TECH_ORDER, null);
        BusinessException e = assertThrows(BusinessException.class,
                () -> tech.pay(PaymentMethod.SIMULATED_CASH, null, 2L, LocalDateTime.now()));
        assertEquals("settlement.paymentMethod.notSelected", e.getMessageKey());
        assertEquals(SettlementStatus.WAIT_PAY, tech.getStatus());
    }

    @Test
    void cashierCannotSilentlyChangeDoctorSelectedMethod() {
        Settlement rx = settlement(SettlementSourceType.PRESCRIPTION, PaymentMethod.SIMULATED_CASH);
        LocalDateTime doctorSelectedAt = LocalDateTime.now().minusMinutes(10);
        rx.setSelectedBy(3L);
        rx.setSelectedAt(doctorSelectedAt);
        BusinessException e = assertThrows(BusinessException.class,
                () -> rx.pay(PaymentMethod.SIMULATED_ONLINE, "  ", 2L, LocalDateTime.now()));
        assertEquals("settlement.paymentMethod.cannotChangeSilently", e.getMessageKey());
        assertEquals(SettlementStatus.WAIT_PAY, rx.getStatus());

        rx.pay(PaymentMethod.SIMULATED_ONLINE, "患者要求改为线上支付", 2L, LocalDateTime.now());
        assertEquals(SettlementStatus.PAID, rx.getStatus());
        // BR-18：改选不覆盖医生原选定方式，原选定 kept；实际支付方式单独记录
        assertEquals(PaymentMethod.SIMULATED_CASH, rx.getSelectedPaymentMethod());
        assertEquals(3L, rx.getSelectedBy());
        assertEquals(doctorSelectedAt, rx.getSelectedAt());
        assertEquals(PaymentMethod.SIMULATED_ONLINE, rx.getPaymentMethod());
        assertEquals("患者要求改为线上支付", rx.getPaymentMethodChangedReason());
        assertEquals(0, new BigDecimal("43.00").compareTo(rx.getPaidAmount()));
    }

    @Test
    void pendingSettlementCanOnlyBeCancelledBeforePayment() {
        LocalDateTime now = LocalDateTime.now();
        Settlement pending = settlement(SettlementSourceType.TECH_ORDER, PaymentMethod.SIMULATED_CASH);
        pending.cancel("医生作废未缴费申请", 9L, now);
        assertEquals(SettlementStatus.CANCELLED, pending.getStatus());
        assertEquals("医生作废未缴费申请", pending.getCancelReason());
        assertEquals(9L, pending.getCancelledBy());
        assertEquals(now, pending.getCancelledAt());
        assertEquals(0, BigDecimal.ZERO.compareTo(pending.getRefundedAmount()));

        BusinessException repeat = assertThrows(BusinessException.class,
                () -> pending.cancel("再次取消", 9L, now));
        assertEquals("settlement.cancel.alreadyCancelled", repeat.getMessageKey());
        BusinessException payCancelled = assertThrows(BusinessException.class,
                () -> pending.pay(PaymentMethod.SIMULATED_CASH, null, 2L, now));
        assertEquals("settlement.pay.invalidStatus", payCancelled.getMessageKey());
        BusinessException refundCancelled = assertThrows(BusinessException.class,
                () -> pending.refund("误退", 2L, now));
        assertEquals("settlement.refund.notPaid", refundCancelled.getMessageKey());

        Settlement paid = settlement(SettlementSourceType.REGISTRATION_FEE, null);
        paid.pay(PaymentMethod.SIMULATED_CASH, null, 2L, now);
        BusinessException cancelPaid = assertThrows(BusinessException.class,
                () -> paid.cancel("来源作废", 9L, now));
        assertEquals("settlement.cancel.notPending", cancelPaid.getMessageKey());
        assertEquals(409, cancelPaid.getStatus());
        assertEquals(SettlementStatus.PAID, paid.getStatus());
    }

    @Test
    void registrationFeeIsSelectedByCashierAtPayment() {
        Settlement reg = settlement(SettlementSourceType.REGISTRATION_FEE, null);
        reg.pay(PaymentMethod.SIMULATED_CASH, null, 2L, LocalDateTime.now());
        assertEquals(SettlementStatus.PAID, reg.getStatus());
        assertEquals(PaymentMethod.SIMULATED_CASH, reg.getSelectedPaymentMethod());
        assertEquals(PaymentMethod.SIMULATED_CASH, reg.getPaymentMethod());
    }

    @Test
    void payIsOnceAndRefundIsFullOnce() {
        Settlement reg = settlement(SettlementSourceType.REGISTRATION_FEE, null);
        LocalDateTime now = LocalDateTime.now();
        reg.pay(PaymentMethod.SIMULATED_CASH, null, 2L, now);
        BusinessException repeat = assertThrows(BusinessException.class,
                () -> reg.pay(PaymentMethod.SIMULATED_CASH, null, 2L, now));
        assertEquals("settlement.pay.invalidStatus", repeat.getMessageKey());
        assertEquals(409, repeat.getStatus());

        reg.refund("退号退费", 2L, now);
        assertEquals(SettlementStatus.REFUNDED, reg.getStatus());
        assertEquals(0, reg.getPaidAmount().compareTo(reg.getRefundedAmount()));
        assertEquals(PaymentMethod.SIMULATED_CASH, reg.getPaymentMethod());
        BusinessException repeatRefund = assertThrows(BusinessException.class, () -> reg.refund("再次退费", 2L, now));
        assertEquals("settlement.refund.alreadyRefunded", repeatRefund.getMessageKey());
    }
}
