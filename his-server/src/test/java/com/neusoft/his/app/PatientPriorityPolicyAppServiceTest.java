package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.PatientPriorityApplication;
import com.neusoft.his.dto.ApplyPriorityPolicyCommand;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.PatientPriorityMapper;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.vo.PatientPriorityStatusVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientPriorityPolicyAppServiceTest {
    @Mock private PatientMapper patientMapper;
    @Mock private PatientPriorityMapper priorityMapper;
    @Mock private NoGenerator noGenerator;
    private PatientPriorityPolicyAppService service;

    @BeforeEach
    void setUp() {
        service = new PatientPriorityPolicyAppService(patientMapper, priorityMapper, noGenerator);
        AuthPrincipal account1 = new AuthPrincipal(1L, "public01", "王建国", AuthPrincipal.CHANNEL_PUBLIC,
                null, null, List.of());
        AuthContext.set(account1);
        Patient patient = new Patient();
        patient.setId(11L);
        patient.setPatientAccountId(1L);
        patient.setName("王建国");
        lenient().when(patientMapper.selectByIdForUpdate(11L)).thenReturn(patient);
    }

    @AfterEach
    void clear() {
        AuthContext.clear();
    }

    @Test
    void applyImmediatelyApprovesAndWritesAutoApprovalAudit() {
        when(noGenerator.nextPriorityApplicationNo()).thenReturn("PRITEST0001");
        AtomicReference<PatientPriorityApplication> stored = new AtomicReference<>();
        doAnswer(inv -> {
            PatientPriorityApplication app = inv.getArgument(0);
            app.setId(101L);
            stored.set(app);
            return 1;
        }).when(priorityMapper).insert(any());
        when(priorityMapper.selectActiveByPatientId(11L)).thenReturn(null).thenAnswer(inv -> stored.get());
        when(priorityMapper.listByPatientId(11L)).thenAnswer(inv -> stored.get() == null ? List.of() : List.of(stored.get()));

        PatientPriorityStatusVO status = service.apply(new ApplyPriorityPolicyCommand(
                11L, "SENIOR_CARE", "本人年满六十周岁，自愿提交教学模拟申请。", true));

        assertNotNull(status.current());
        assertEquals("SENIOR_CARE", status.current().policyCode());
        assertEquals("APPROVED", status.current().status());
        assertEquals("TEACHING_IMMEDIATE_AUTO", status.current().approvalMode());
        assertTrue(status.current().policyNameZh().contains("教学模拟"));
        assertEquals("PRITEST0001", status.current().applicationNo());
        ArgumentCaptor<PatientPriorityApplication> saved = ArgumentCaptor.forClass(PatientPriorityApplication.class);
        verify(priorityMapper).insert(saved.capture());
        assertEquals(1L, saved.getValue().getApplicantAccountId());
        assertEquals(true, saved.getValue().getDeclarationConfirmed());
        assertEquals("APPROVED", saved.getValue().getStatus());
        assertNull(saved.getValue().getEndedAt());
        verify(priorityMapper, never()).replaceActive(any(), any());
        verify(priorityMapper).insertEvent(eq(101L), eq(11L), eq("AUTO_APPROVED"), isNull(), eq("APPROVED"),
                eq(1L), eq("TEACHING_SIMULATION_SELF_DECLARATION_NO_STAFF_REVIEW"));
    }

    @Test
    void changingPolicyPreservesOldApplicationAsReplacedAndAuditsBoth() {
        PatientPriorityApplication old = new PatientPriorityApplication();
        old.setId(100L); old.setPatientId(11L); old.setApplicantAccountId(1L); old.setPolicyCode("SENIOR_CARE");
        old.setPolicyNameZh("老年关爱优待（教学模拟）"); old.setPolicyNameEn("Senior care priority (teaching demo)");
        old.setDeclaredStatement("原先的声明"); old.setStatus("APPROVED"); old.setSubmittedAt(LocalDateTime.now().minusMinutes(5));
        when(noGenerator.nextPriorityApplicationNo()).thenReturn("PRITEST0002");
        when(priorityMapper.replaceActive(eq(11L), any(LocalDateTime.class))).thenReturn(1);
        AtomicReference<PatientPriorityApplication> stored = new AtomicReference<>();
        doAnswer(inv -> { PatientPriorityApplication app = inv.getArgument(0); app.setId(102L); stored.set(app); return 1; })
                .when(priorityMapper).insert(any());
        when(priorityMapper.selectActiveByPatientId(11L)).thenReturn(old).thenAnswer(inv -> stored.get());
        when(priorityMapper.listByPatientId(11L)).thenAnswer(inv -> stored.get() == null ? List.of(old) : List.of(stored.get(), old));

        PatientPriorityStatusVO status = service.apply(new ApplyPriorityPolicyCommand(
                11L, "HONOR_CARE", "本人为退役军人，自愿申请荣誉关爱教学模拟类型。", true));

        assertEquals("HONOR_CARE", status.current().policyCode());
        assertEquals(List.of("HONOR_CARE", "SENIOR_CARE"), status.history().stream().map(PatientPriorityStatusVO.ApplicationVO::policyCode).toList());
        assertEquals("原先的声明", old.getDeclaredStatement());
        assertEquals("APPROVED", old.getStatus(), "service only inserts event for old; guarded SQL changes its status to REPLACED");
        verify(priorityMapper).replaceActive(eq(11L), any(LocalDateTime.class));
        verify(priorityMapper).insertEvent(eq(100L), eq(11L), eq("REPLACED"), eq("APPROVED"), eq("REPLACED"),
                eq(1L), eq("REPLACED_BY:PRITEST0002"));
        verify(priorityMapper).insertEvent(eq(102L), eq(11L), eq("AUTO_APPROVED"), isNull(), eq("APPROVED"),
                eq(1L), eq("TEACHING_SIMULATION_SELF_DECLARATION_NO_STAFF_REVIEW"));
    }

    @Test
    void cannotApplyForPatientOutsideCurrentAccount() {
        Patient foreign = new Patient();
        foreign.setId(11L); foreign.setPatientAccountId(2L); foreign.setName("李梅");
        when(patientMapper.selectByIdForUpdate(11L)).thenReturn(foreign);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.apply(
                new ApplyPriorityPolicyCommand(11L, "SENIOR_CARE", "代他人提交模拟申请", true)));
        assertEquals(403, ex.getStatus());
        assertEquals("priority.patient.notFound", ex.getMessageKey());
        verify(priorityMapper, never()).insert(any());
        verify(noGenerator, never()).nextPriorityApplicationNo();
    }

    @Test
    void requiresConfirmationAndMeaningfulStatementBeforeTouchingPatient() {
        BusinessException unconfirmed = assertThrows(BusinessException.class, () -> service.apply(
                new ApplyPriorityPolicyCommand(11L, "SENIOR_CARE", "本人年满六十周岁申请", false)));
        assertEquals("priority.confirm.required", unconfirmed.getMessageKey());
        BusinessException tooShort = assertThrows(BusinessException.class, () -> service.apply(
                new ApplyPriorityPolicyCommand(11L, "SENIOR_CARE", "短", true)));
        assertEquals("priority.statement.invalid", tooShort.getMessageKey());
        BusinessException invalidPolicy = assertThrows(BusinessException.class, () -> service.apply(
                new ApplyPriorityPolicyCommand(11L, "NOT_A_POLICY", "本人年满六十周岁申请", true)));
        assertEquals("priority.policy.invalid", invalidPolicy.getMessageKey());
        verify(patientMapper, never()).selectByIdForUpdate(any());
        verify(priorityMapper, never()).insert(any());
    }

    @Test
    void withdrawKeepsHistoryAndWritesWithdrawnAudit() {
        PatientPriorityApplication active = new PatientPriorityApplication();
        active.setId(103L); active.setPatientId(11L); active.setApplicantAccountId(1L);
        active.setPolicyCode("CHILD_CARE"); active.setPolicyNameZh("儿童关爱优待（教学模拟）");
        active.setPolicyNameEn("Child care priority (teaching demo)"); active.setStatus("APPROVED");
        active.setDeclaredStatement("由监护人代为声明"); active.setApprovalMode("TEACHING_IMMEDIATE_AUTO");
        active.setSubmittedAt(LocalDateTime.now().minusMinutes(1));
        when(priorityMapper.selectById(103L)).thenReturn(active);
        when(priorityMapper.selectByIdForUpdate(103L)).thenReturn(active);
        when(priorityMapper.withdraw(eq(103L), eq(11L), any(LocalDateTime.class))).thenAnswer(inv -> {
            active.setStatus("WITHDRAWN"); active.setEndedAt(inv.getArgument(2)); return 1;
        });
        when(priorityMapper.selectActiveByPatientId(11L)).thenReturn(null);
        when(priorityMapper.listByPatientId(11L)).thenAnswer(inv -> List.of(active));

        PatientPriorityStatusVO status = service.withdraw(103L);

        assertNull(status.current());
        assertEquals(1, status.history().size());
        assertEquals("WITHDRAWN", status.history().get(0).status());
        assertEquals("由监护人代为声明", status.history().get(0).declaredStatement());
        assertNotNull(status.history().get(0).endedAt());
        verify(priorityMapper).withdraw(eq(103L), eq(11L), any(LocalDateTime.class));
        verify(priorityMapper).insertEvent(eq(103L), eq(11L), eq("WITHDRAWN"), eq("APPROVED"), eq("WITHDRAWN"),
                eq(1L), eq("WITHDRAWN_BY_ACCOUNT_HOLDER"));
    }
}
