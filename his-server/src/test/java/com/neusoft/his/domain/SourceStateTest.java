package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.ReturnOrderStatus;
import com.neusoft.his.common.enums.TechOrderStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SourceStateTest {

    @Test
    void onlyPrescribingDoctorCanVoidUnpaidOrdersAndPrescriptions() {
        LocalDateTime now = LocalDateTime.now();
        TechOrder order = new TechOrder();
        order.setPrescribingDoctorId(3L);
        order.setStatus(TechOrderStatus.WAIT_PAY);
        assertEquals("techOrder.void.notPrescribingDoctor",
                assertThrows(BusinessException.class, () -> order.voidUnpaid(4L, now)).getMessageKey());
        assertEquals(TechOrderStatus.WAIT_PAY, order.getStatus());
        order.voidUnpaid(3L, now);
        assertEquals(TechOrderStatus.VOIDED, order.getStatus());
        assertEquals("techOrder.void.invalidStatus",
                assertThrows(BusinessException.class, () -> order.voidUnpaid(3L, now)).getMessageKey());
        assertEquals("techOrder.refund.voided",
                assertThrows(BusinessException.class, order::validateRefundable).getMessageKey());

        TechOrder paidOrder = new TechOrder();
        paidOrder.setPrescribingDoctorId(3L);
        paidOrder.setStatus(TechOrderStatus.WAIT_PAY);
        paidOrder.markPaid();
        assertEquals("techOrder.void.invalidStatus",
                assertThrows(BusinessException.class, () -> paidOrder.voidUnpaid(3L, now)).getMessageKey());
        assertEquals(TechOrderStatus.WAIT_EXECUTE, paidOrder.getStatus());

        Prescription rx = new Prescription();
        rx.setDoctorId(3L);
        rx.setStatus(PrescriptionStatus.WAIT_PAY);
        assertEquals("prescription.void.notPrescribingDoctor",
                assertThrows(BusinessException.class, () -> rx.voidUnpaid(4L, now)).getMessageKey());
        rx.voidUnpaid(3L, now);
        assertEquals(PrescriptionStatus.VOIDED, rx.getStatus());
        assertEquals("prescription.void.invalidStatus",
                assertThrows(BusinessException.class, () -> rx.voidUnpaid(3L, now)).getMessageKey());

        Prescription paidRx = new Prescription();
        paidRx.setDoctorId(3L);
        paidRx.setStatus(PrescriptionStatus.WAIT_PAY);
        paidRx.markPaid();
        assertEquals("prescription.void.invalidStatus",
                assertThrows(BusinessException.class, () -> paidRx.voidUnpaid(3L, now)).getMessageKey());
    }

    @Test
    void techOrderRefundDependsOnActualStartFact() {
        LocalDateTime now = LocalDateTime.now();
        TechOrder order = new TechOrder();
        order.setStatus(TechOrderStatus.WAIT_PAY);
        order.markPaid();
        assertEquals(TechOrderStatus.WAIT_EXECUTE, order.getStatus());

        // 保存草稿不改变状态，也不影响可退判断（BR-07 以实际开始执行为准）
        order.setResultContentDraft("draft");
        order.validateRefundable();
        order.markRefunded(now);
        assertEquals(TechOrderStatus.REFUNDED, order.getStatus());

        TechOrder started = new TechOrder();
        started.setStatus(TechOrderStatus.WAIT_EXECUTE);
        started.setStartedAt(now.minusMinutes(1));
        BusinessException e = assertThrows(BusinessException.class, started::validateRefundable);
        assertEquals("techOrder.refund.started", e.getMessageKey());

        TechOrder completed = new TechOrder();
        completed.setStatus(TechOrderStatus.COMPLETED);
        assertEquals("techOrder.refund.completed",
                assertThrows(BusinessException.class, completed::validateRefundable).getMessageKey());
    }

    @Test
    void prescriptionRefundAndReturnFlow() {
        LocalDateTime now = LocalDateTime.now();
        Prescription rx = new Prescription();
        rx.setStatus(PrescriptionStatus.WAIT_PAY);
        rx.markPaid();
        assertEquals(PrescriptionStatus.WAIT_DISPENSE, rx.getStatus());
        rx.markRefunded(now);
        assertEquals(PrescriptionStatus.REFUNDED, rx.getStatus());

        Prescription dispensed = new Prescription();
        dispensed.setStatus(PrescriptionStatus.DISPENSED);
        assertEquals("prescription.refund.dispensedNeedsReturn",
                assertThrows(BusinessException.class, dispensed::validateRefundable).getMessageKey());
        dispensed.markReturned(now);
        assertEquals(PrescriptionStatus.RETURNED, dispensed.getStatus());
        assertEquals("prescription.refund.alreadyReturned",
                assertThrows(BusinessException.class, dispensed::validateRefundable).getMessageKey());
    }

    @Test
    void returnOrderCompletesRefundOnce() {
        LocalDateTime now = LocalDateTime.now();
        ReturnOrder ro = new ReturnOrder();
        ro.setStatus(ReturnOrderStatus.WAIT_REFUND);
        ro.completeRefund(now);
        assertEquals(ReturnOrderStatus.COMPLETED, ro.getStatus());
        assertThrows(BusinessException.class, () -> ro.completeRefund(now));
    }
}
