package com.neusoft.his.domain;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PaymentMethod;
import com.neusoft.his.common.enums.PrescriptionStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrescriptionLifecycleTest {

    @Test
    void p0PaymentPolicyOnlyOpensCashAndOnlineInsuranceDemoIsReserved() {
        assertTrue(PaymentMethod.SIMULATED_CASH.isAvailableNow());
        assertTrue(PaymentMethod.SIMULATED_ONLINE.isAvailableNow());
        assertFalse(PaymentMethod.MEDICAL_INSURANCE_CARD_DEMO.isAvailableNow());
    }

    private Prescription prescription(PrescriptionStatus status) {
        Prescription prescription = new Prescription();
        prescription.setId(11L);
        prescription.setDoctorId(3L);
        prescription.setRegistrationId(1L);
        prescription.setTotalAmount(new BigDecimal("12.50"));
        prescription.setStatus(status);
        return prescription;
    }

    @Test
    void ownerCanVoidOnlyUnpaidPrescription() {
        LocalDateTime now = LocalDateTime.now();
        Prescription unpaid = prescription(PrescriptionStatus.WAIT_PAY);
        unpaid.voidUnpaid(3L, now);
        assertEquals(PrescriptionStatus.VOIDED, unpaid.getStatus());
        assertEquals(now, unpaid.getUpdatedAt());

        BusinessException wrongDoctor = assertThrows(BusinessException.class,
                () -> prescription(PrescriptionStatus.WAIT_PAY).voidUnpaid(4L, now));
        assertEquals(403, wrongDoctor.getStatus());
        assertEquals("prescription.void.notPrescribingDoctor", wrongDoctor.getMessageKey());

        BusinessException paid = assertThrows(BusinessException.class,
                () -> prescription(PrescriptionStatus.WAIT_DISPENSE).voidUnpaid(3L, now));
        assertEquals("prescription.void.invalidStatus", paid.getMessageKey());
    }

    @Test
    void dispenseRequiresWaitDispenseAndRecordsTime() {
        LocalDateTime now = LocalDateTime.now();
        Prescription ready = prescription(PrescriptionStatus.WAIT_DISPENSE);
        ready.markDispensed(now);
        assertEquals(PrescriptionStatus.DISPENSED, ready.getStatus());
        assertEquals(now, ready.getDispensedAt());
        assertEquals(now, ready.getUpdatedAt());

        Prescription unpaid = prescription(PrescriptionStatus.WAIT_PAY);
        BusinessException e = assertThrows(BusinessException.class, () -> unpaid.markDispensed(now));
        assertEquals("pharmacy.dispense.invalidStatus", e.getMessageKey());
        assertEquals(PrescriptionStatus.WAIT_PAY, unpaid.getStatus());
        assertNull(unpaid.getDispensedAt());

        BusinessException repeat = assertThrows(BusinessException.class, () -> ready.markDispensed(now));
        assertEquals("pharmacy.dispense.invalidStatus", repeat.getMessageKey());
    }

    @Test
    void medicalRecordRevisionKeepsAllSixContentFields() {
        MedicalRecord record = new MedicalRecord();
        record.reviseContent("主诉", "现病史", "既往史", "初步诊断", "最终诊断", "医嘱");
        assertEquals("主诉", record.getChiefComplaint());
        assertEquals("现病史", record.getPresentIllness());
        assertEquals("既往史", record.getPastHistory());
        assertEquals("初步诊断", record.getPreliminaryDiagnosis());
        assertEquals("最终诊断", record.getFinalDiagnosis());
        assertEquals("医嘱", record.getDoctorAdvice());
        record.reviseContent("主诉2", "现病史2", "", "初步诊断2", "最终诊断2", "医嘱2");
        assertEquals("最终诊断2", record.getFinalDiagnosis());
        assertNotNull(record.getChiefComplaint());
    }
}
