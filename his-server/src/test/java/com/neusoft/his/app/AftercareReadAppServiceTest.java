package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.PrescriptionStatus;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.domain.MedicalRecord;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.Prescription;
import com.neusoft.his.domain.PrescriptionItem;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.domain.TechOrderItem;
import com.neusoft.his.mapper.MedicalRecordMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.PrescriptionItemMapper;
import com.neusoft.his.mapper.PrescriptionMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.TechOrderItemMapper;
import com.neusoft.his.mapper.TechOrderMapper;
import com.neusoft.his.mapper.TechReportMapper;
import com.neusoft.his.mapper.PatientVisitSummaryMapper;
import com.neusoft.his.vo.AftercareMedicationVO;
import com.neusoft.his.vo.AftercareVisitDetailVO;
import com.neusoft.his.vo.AftercareVisitSummaryVO;
import com.neusoft.his.vo.TechOrderVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AftercareReadAppServiceTest {

    @Mock private RegistrationMapper registrationMapper;
    @Mock private PatientMapper patientMapper;
    @Mock private MedicalRecordMapper medicalRecordMapper;
    @Mock private PrescriptionMapper prescriptionMapper;
    @Mock private PrescriptionItemMapper prescriptionItemMapper;
    @Mock private TechOrderMapper techOrderMapper;
    @Mock private TechOrderItemMapper techOrderItemMapper;
    @Mock private TechReportMapper techReportMapper;
    @Mock private ObjectMapper objectMapper;
    @Mock private PrescriptionReviewAppService prescriptionReviewAppService;
    @Mock private PatientVisitSummaryMapper visitSummaryMapper;
    @InjectMocks private AftercareReadAppService service;

    @BeforeEach
    void loginPublic() {
        AuthContext.set(new AuthPrincipal(7L, "public07", "测试账号", AuthPrincipal.CHANNEL_PUBLIC,
                null, null, List.of()));
    }

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    private Registration registration(RegistrationStatus status) {
        Registration r = new Registration();
        r.setId(101L);
        r.setRegistrationNo("REG-AFTERCARE-101");
        r.setPatientId(501L);
        r.setDoctorId(31L);
        r.setStatus(status);
        r.setScheduleWorkDate(LocalDate.of(2026, 12, 29));
        r.setSchedulePeriod("AM");
        r.setDepartmentNameZh("全科门诊");
        r.setDepartmentNameEn("General Clinic");
        r.setDoctorNameZh("方医生");
        r.setDoctorNameEn("Dr. Fang");
        r.setPatientName("内部患者姓名");
        r.setPatientPhone("13800000000");
        r.setPatientDocumentNo("DOC-SECRET");
        return r;
    }

    private Patient patient(Long accountId) {
        Patient p = new Patient();
        p.setId(501L);
        p.setPatientAccountId(accountId);
        return p;
    }

    @Test
    void listUsesOnlyAuthenticatedAccountAndCompletedStatus() {
        when(registrationMapper.list(null, 7L, "COMPLETED", null, null))
                .thenReturn(List.of(registration(RegistrationStatus.COMPLETED)));
        List<AftercareVisitSummaryVO> result = service.listMyVisits();
        assertEquals(1, result.size());
        AftercareVisitSummaryVO visit = result.get(0);
        assertEquals(101L, visit.registrationId());
        assertEquals("2026-12-29", visit.visitDate());
        assertEquals("AM", visit.period());
        assertEquals("全科门诊", visit.departmentNameZh());
        assertEquals("方医生", visit.doctorNameZh());
        assertEquals(List.of("registrationId", "registrationNo", "visitDate", "period",
                        "departmentNameZh", "departmentNameEn", "doctorNameZh", "doctorNameEn"),
                Arrays.stream(AftercareVisitSummaryVO.class.getRecordComponents()).map(c -> c.getName()).toList());
        verify(medicalRecordMapper, never()).selectByRegistrationId(101L);
    }

    @Test
    void detailReturnsWhiteListedFieldsAndOnlyDispensedAndCompletedItems() {
        Registration r = registration(RegistrationStatus.COMPLETED);
        when(registrationMapper.selectById(101L)).thenReturn(r);
        when(patientMapper.selectById(501L)).thenReturn(patient(7L));
        MedicalRecord record = new MedicalRecord();
        record.setRegistrationId(101L);
        record.setChiefComplaint("内部主诉不应返回");
        record.setPresentIllness("内部现病史不应返回");
        record.setPastHistory("内部既往史不应返回");
        record.setPreliminaryDiagnosis("内部初步诊断不应返回");
        record.setFinalDiagnosis("急性上呼吸道感染（教学示例）");
        record.setDoctorAdvice("多饮水、注意休息，如有加重及时复诊。");
        when(medicalRecordMapper.selectByRegistrationId(101L)).thenReturn(record);

        Prescription dispensed = new Prescription();
        dispensed.setId(201L);
        dispensed.setStatus(PrescriptionStatus.DISPENSED);
        Prescription refunded = new Prescription();
        refunded.setId(202L);
        refunded.setStatus(PrescriptionStatus.RETURNED);
        when(prescriptionMapper.listByRegistrationId(101L)).thenReturn(List.of(dispensed, refunded));
        PrescriptionItem item = new PrescriptionItem();
        item.setDrugNameSnapshot("对乙酰氨基酚片（教学示例）");
        item.setSpecSnapshot("0.5g×12片");
        item.setQuantity(1);
        item.setUsageMethod("口服");
        item.setDosage("1片");
        item.setFrequency("必要时");
        item.setDays(3);
        when(prescriptionItemMapper.listByPrescriptionId(201L)).thenReturn(List.of(item));

        TechOrderVO completed = new TechOrderVO();
        completed.setId(301L);
        completed.setOrderNo("TECH-AFTERCARE-301");
        completed.setTechType("LAB");
        completed.setStatus("COMPLETED");
        completed.setCompletedAt("2026-12-29 10:30:00");
        completed.setResultContent("内部结果原文不应返回");
        completed.setResultContentDraft("内部草稿不应返回");
        TechOrderVO pending = new TechOrderVO();
        pending.setId(302L);
        pending.setStatus("WAIT_EXECUTE");
        when(techOrderMapper.listByRegistrationId(101L)).thenReturn(List.of(completed, pending));
        TechOrderItem orderItem = new TechOrderItem();
        orderItem.setItemNameSnapshot("血常规");
        when(techOrderItemMapper.listByOrderId(301L)).thenReturn(List.of(orderItem));

        AftercareVisitDetailVO detail = service.getMyVisit(101L);
        assertEquals("急性上呼吸道感染（教学示例）", detail.finalDiagnosis());
        assertEquals("多饮水、注意休息，如有加重及时复诊。", detail.doctorAdvice());
        assertEquals(1, detail.medications().size());
        AftercareMedicationVO med = detail.medications().get(0);
        assertEquals("对乙酰氨基酚片（教学示例）", med.drugName());
        assertEquals("0.5g×12片", med.specification());
        assertEquals("口服", med.usageMethod());
        assertEquals("1片", med.dosage());
        assertEquals("必要时", med.frequency());
        assertEquals(3, med.days());
        assertEquals(1, detail.examinations().size());
        assertEquals(List.of("血常规"), detail.examinations().get(0).itemNames());
        assertEquals("LAB", detail.examinations().get(0).techType());
        assertEquals("2026-12-29 10:30:00", detail.examinations().get(0).completedAt());
        assertTrue(detail.releasedReports().isEmpty());
        assertTrue(detail.medicationGuidances().isEmpty());
        assertNull(detail.publishedSummary());
        verify(prescriptionItemMapper, never()).listByPrescriptionId(202L);
        verify(techOrderItemMapper, never()).listByOrderId(302L);

        List<String> detailFields = Arrays.stream(AftercareVisitDetailVO.class.getRecordComponents())
                .map(c -> c.getName()).toList();
        assertFalse(detailFields.contains("preliminaryDiagnosis"));
        assertFalse(detailFields.contains("presentIllness"));
        assertFalse(detailFields.contains("pastHistory"));
        assertFalse(detailFields.contains("resultContent"));
        assertFalse(detailFields.contains("resultContentDraft"));
        assertTrue(detailFields.contains("releasedReports"));
        assertTrue(detailFields.contains("medicationGuidances"));
        assertTrue(detailFields.contains("publishedSummary"));
        assertEquals(List.of("drugName", "specification", "quantity", "usageMethod", "dosage", "frequency", "days"),
                Arrays.stream(AftercareMedicationVO.class.getRecordComponents()).map(c -> c.getName()).toList());
        assertEquals(List.of("orderNo", "techType", "itemNames", "completedAt"),
                Arrays.stream(detail.examinations().get(0).getClass().getRecordComponents()).map(c -> c.getName()).toList());
    }

    @Test
    void otherAccountCannotDiscoverCompletedVisit() {
        when(registrationMapper.selectById(101L)).thenReturn(registration(RegistrationStatus.COMPLETED));
        when(patientMapper.selectById(501L)).thenReturn(patient(999L));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.getMyVisit(101L));
        assertSameInvisible(ex);
        verify(medicalRecordMapper, never()).selectByRegistrationId(101L);
        verify(prescriptionMapper, never()).listByRegistrationId(101L);
        verify(techOrderMapper, never()).listByRegistrationId(101L);
    }

    @Test
    void missingOrNotCompletedUsesSameInvisibleResponse() {
        BusinessException missing = assertThrows(BusinessException.class, () -> service.getMyVisit(101L));
        assertSameInvisible(missing);
        when(registrationMapper.selectById(101L)).thenReturn(registration(RegistrationStatus.WAIT_CONSULTATION));
        BusinessException notCompleted = assertThrows(BusinessException.class, () -> service.getMyVisit(101L));
        assertSameInvisible(notCompleted);
        verify(patientMapper, never()).selectById(501L);
        verify(medicalRecordMapper, never()).selectByRegistrationId(101L);
    }

    @Test
    void completedVisitWithoutFinalRecordStillReturnsEmptySafeSections() {
        when(registrationMapper.selectById(101L)).thenReturn(registration(RegistrationStatus.COMPLETED));
        when(patientMapper.selectById(501L)).thenReturn(patient(7L));
        when(prescriptionMapper.listByRegistrationId(101L)).thenReturn(List.of());
        when(techOrderMapper.listByRegistrationId(101L)).thenReturn(List.of());
        AftercareVisitDetailVO detail = service.getMyVisit(101L);
        assertNull(detail.finalDiagnosis());
        assertNull(detail.doctorAdvice());
        assertTrue(detail.medications().isEmpty());
        assertTrue(detail.examinations().isEmpty());
    }

    private void assertSameInvisible(BusinessException ex) {
        assertEquals(403, ex.getStatus());
        assertEquals("aftercare.visit.notFound", ex.getMessageKey());
    }
}
