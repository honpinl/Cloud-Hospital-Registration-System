package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.RegistrationStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.domain.MedicalRecord;
import com.neusoft.his.domain.Registration;
import com.neusoft.his.dto.AcceptRegistrationCommand;
import com.neusoft.his.dto.CompleteConsultationCommand;
import com.neusoft.his.dto.SaveMedicalRecordCommand;
import com.neusoft.his.mapper.MedicalRecordMapper;
import com.neusoft.his.mapper.RegistrationMapper;
import com.neusoft.his.mapper.TechOrderMapper;
import com.neusoft.his.vo.MedicalRecordVO;
import com.neusoft.his.vo.OutpatientVisitVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutpatientAppServiceTest {

    @Mock private RegistrationMapper registrationMapper;
    @Mock private MedicalRecordMapper medicalRecordMapper;
    @Mock private TechOrderMapper techOrderMapper;
    @Mock private BusinessLogService businessLogService;
    @InjectMocks private OutpatientAppService service;

    @BeforeEach
    void loginDoctor() {
        AuthContext.set(new AuthPrincipal(3L, "doctor01", "李医生", AuthPrincipal.CHANNEL_STAFF,
                RoleCode.OUTPATIENT_DOCTOR, 1L, List.of("doctor.workbench")));
    }

    @AfterEach
    void clearContext() {
        AuthContext.clear();
    }

    private Registration registration(RegistrationStatus status) {
        Registration registration = new Registration();
        registration.setId(1L);
        registration.setRegistrationNo("REG-TEST-0001");
        registration.setPatientId(10L);
        registration.setPatientName("测试患者");
        registration.setDoctorId(3L);
        registration.setStatus(status);
        registration.setCreatedAt(LocalDateTime.now());
        registration.setUpdatedAt(LocalDateTime.now());
        return registration;
    }

    @Test
    void scheduledDoctorCanAcceptWaitingRegistration() {
        Registration registration = registration(RegistrationStatus.WAIT_CONSULTATION);
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(registration);
        when(registrationMapper.selectById(1L)).thenReturn(registration);
        OutpatientVisitVO result = service.acceptRegistration(new AcceptRegistrationCommand(1L));
        assertEquals("IN_CONSULTATION", result.status());
        assertEquals(3L, result.doctorId());
        verify(registrationMapper).update(registration);
        verify(businessLogService).log(eq(BusinessObjectType.REGISTRATION), eq(1L), eq("ACCEPT_CONSULTATION"),
                eq("WAIT_CONSULTATION"), eq("IN_CONSULTATION"), any(), eq(3L), eq("李医生"),
                eq(10L), eq(1L), eq(null), eq(null), any(String.class));
    }

    @Test
    void otherDoctorCannotAcceptOrComplete() {
        Registration registration = registration(RegistrationStatus.WAIT_CONSULTATION);
        registration.setDoctorId(4L);
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(registration);
        BusinessException accept = assertThrows(BusinessException.class,
                () -> service.acceptRegistration(new AcceptRegistrationCommand(1L)));
        assertEquals("registration.accept.notScheduledDoctor", accept.getMessageKey());
        verify(registrationMapper, never()).update(any());

        Registration consulting = registration(RegistrationStatus.IN_CONSULTATION);
        consulting.setDoctorId(4L);
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(consulting);
        BusinessException complete = assertThrows(BusinessException.class,
                () -> service.completeConsultation(new CompleteConsultationCommand(1L)));
        assertEquals("registration.complete.notConsultingDoctor", complete.getMessageKey());
        verify(businessLogService, never()).log(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void saveCreatesOnceThenUpdatesSameRecordWithTrimmedText() {
        Registration registration = registration(RegistrationStatus.IN_CONSULTATION);
        AtomicReference<MedicalRecord> stored = new AtomicReference<>();
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(registration);
        when(medicalRecordMapper.selectByRegistrationId(1L)).thenAnswer(invocation -> stored.get());
        doAnswer(invocation -> {
            MedicalRecord record = invocation.getArgument(0);
            record.setId(71L);
            stored.set(record);
            return 1;
        }).when(medicalRecordMapper).insert(any(MedicalRecord.class));
        SaveMedicalRecordCommand command = new SaveMedicalRecordCommand(1L,
                "  头痛  ", "  三小时  ", "", "  上呼吸道感染  ", "", "  多休息  ");
        MedicalRecordVO created = service.saveMedicalRecord(command);
        assertEquals(71L, created.id());
        assertEquals("头痛", created.chiefComplaint());
        assertEquals("上呼吸道感染", created.preliminaryDiagnosis());
        assertFalse(created.readOnly());
        verify(medicalRecordMapper).insert(any(MedicalRecord.class));

        when(medicalRecordMapper.updateContent(any(MedicalRecord.class))).thenReturn(1);
        MedicalRecordVO updated = service.saveMedicalRecord(new SaveMedicalRecordCommand(1L,
                "头痛", "三小时", "", "上呼吸道感染", "病毒性感冒", "多休息"));
        assertEquals(71L, updated.id());
        assertEquals("病毒性感冒", updated.finalDiagnosis());
        verify(medicalRecordMapper).updateContent(stored.get());
        verify(medicalRecordMapper, times(1)).insert(any(MedicalRecord.class));
    }

    @Test
    void completedVisitIsReadOnlyAndStillCanCompleteWithoutPrescription() {
        Registration consulting = registration(RegistrationStatus.IN_CONSULTATION);
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(consulting);
        when(registrationMapper.selectById(1L)).thenReturn(consulting);
        when(medicalRecordMapper.selectByRegistrationId(1L)).thenReturn(null);
        OutpatientVisitVO completed = service.completeConsultation(new CompleteConsultationCommand(1L));
        assertEquals("COMPLETED", completed.status());
        verify(registrationMapper).update(consulting);

        Registration finished = registration(RegistrationStatus.COMPLETED);
        when(registrationMapper.selectByIdForUpdate(1L)).thenReturn(finished);
        BusinessException readOnly = assertThrows(BusinessException.class,
                () -> service.saveMedicalRecord(new SaveMedicalRecordCommand(1L,
                        "主诉", "", "", "", "", "")));
        assertEquals("medicalRecord.readOnly", readOnly.getMessageKey());
        verify(medicalRecordMapper, never()).updateContent(any());
    }

    @Test
    void emptyMedicalRecordIsRejectedBeforeLoadingRegistration() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> service.saveMedicalRecord(new SaveMedicalRecordCommand(1L, " ", null, "", "", "", "")));
        assertEquals("medicalRecord.empty", e.getMessageKey());
        verify(registrationMapper, never()).selectByIdForUpdate(any());
    }
}
