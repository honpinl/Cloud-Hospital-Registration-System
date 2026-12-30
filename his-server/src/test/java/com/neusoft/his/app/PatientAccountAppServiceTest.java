package com.neusoft.his.app;

import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.auth.AuthSessionService;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.domain.Patient;
import com.neusoft.his.domain.PatientAccount;
import com.neusoft.his.domain.UserPreference;
import com.neusoft.his.dto.ForgotPasswordCommand;
import com.neusoft.his.dto.PublicLoginCommand;
import com.neusoft.his.dto.PublicRegisterCommand;
import com.neusoft.his.mapper.PatientAccountMapper;
import com.neusoft.his.mapper.PatientMapper;
import com.neusoft.his.mapper.UserPreferenceMapper;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.support.PasswordHasher;
import com.neusoft.his.vo.PublicLoginVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientAccountAppServiceTest {

    @Mock private PatientAccountMapper accountMapper;
    @Mock private UserPreferenceMapper preferenceMapper;
    @Mock private PatientMapper patientMapper;
    @Mock private NoGenerator noGenerator;
    @Mock private AuthSessionService sessionService;
    @Mock private BusinessLogService businessLogService;
    @Mock private P1bAppService p1bAppService;
    @InjectMocks private PatientAccountAppService service;

    private static PublicRegisterCommand validCommand() {
        return new PublicRegisterCommand(null, "Test@123456", "张三", "13800138000",
                "zhangsan@example.com", "ID_CARD", "11010119900101123x", "MALE", "1990-01-01");
    }

    @Test
    void registerUsesRealNameAsAccountNameAndCreatesFirstPatient() {
        when(accountMapper.selectByLoginName("张三")).thenReturn(null);
        when(accountMapper.selectByName("张三")).thenReturn(List.of());
        when(patientMapper.selectByDocument("ID_CARD", "11010119900101123X")).thenReturn(null);
        doAnswer(invocation -> {
            PatientAccount account = invocation.getArgument(0);
            account.setId(7L);
            return 1;
        }).when(accountMapper).insert(any(PatientAccount.class));
        when(noGenerator.nextPatientNo()).thenReturn("P20261229160000000001");
        doAnswer(invocation -> {
            Patient patient = invocation.getArgument(0);
            patient.setId(11L);
            return 1;
        }).when(patientMapper).insert(any(Patient.class));
        when(sessionService.issue(7L, AuthPrincipal.CHANNEL_PUBLIC)).thenReturn("public-token");

        PublicLoginVO result = service.register(validCommand());

        assertEquals("public-token", result.token());
        assertEquals("张三", result.account().loginName());
        assertEquals("张三", result.account().name());
        assertEquals("zh-CN", result.account().preference().language());

        ArgumentCaptor<PatientAccount> accountCaptor = ArgumentCaptor.forClass(PatientAccount.class);
        verify(accountMapper).insert(accountCaptor.capture());
        PatientAccount savedAccount = accountCaptor.getValue();
        assertEquals("张三", savedAccount.getLoginName());
        assertEquals("张三", savedAccount.getName());
        assertEquals("13800138000", savedAccount.getPhone());
        assertFalse("Test@123456".equals(savedAccount.getPasswordHash()));
        assertTrue(PasswordHasher.matches("Test@123456", savedAccount.getPasswordHash()));

        ArgumentCaptor<UserPreference> preferenceCaptor = ArgumentCaptor.forClass(UserPreference.class);
        verify(preferenceMapper).insert(preferenceCaptor.capture());
        assertEquals(7L, preferenceCaptor.getValue().getPatientAccountId());
        assertEquals("zh-CN", preferenceCaptor.getValue().getLanguage());

        ArgumentCaptor<Patient> patientCaptor = ArgumentCaptor.forClass(Patient.class);
        verify(patientMapper).insert(patientCaptor.capture());
        Patient savedPatient = patientCaptor.getValue();
        assertEquals(7L, savedPatient.getPatientAccountId());
        assertEquals("P20261229160000000001", savedPatient.getPatientNo());
        assertEquals("张三", savedPatient.getName());
        assertEquals("ID_CARD", savedPatient.getDocumentType());
        assertEquals("11010119900101123X", savedPatient.getDocumentNo());
        assertEquals("13800138000", savedPatient.getPhone());
        assertEquals("MALE", savedPatient.getGender());
        assertEquals(LocalDate.of(1990, 1, 1), savedPatient.getBirthDate());

        verify(businessLogService).log(eq(BusinessObjectType.PATIENT_ACCOUNT), eq(7L), eq("REGISTER"),
                isNull(), eq("ENABLED"), eq(OperatorType.PATIENT), eq(7L), eq("张三"),
                isNull(), isNull(), isNull(), isNull(), contains("accountName=张三"));
        verify(businessLogService).log(eq(BusinessObjectType.PATIENT), eq(11L), eq("CREATE"),
                isNull(), eq("LINKED_TO_ACCOUNT"), eq(OperatorType.PATIENT), eq(7L), eq("张三"),
                eq(11L), isNull(), isNull(), isNull(), contains("P20261229160000000001"));
    }

    @Test
    void registerRejectsDuplicateRealNameWithoutCreatingAnything() {
        PatientAccount existing = new PatientAccount();
        existing.setId(1L);
        existing.setLoginName("张三");
        existing.setName("张三");
        when(accountMapper.selectByLoginName("张三")).thenReturn(existing);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.register(validCommand()));

        assertEquals("account.loginName.exists", ex.getMessageKey());
        verify(accountMapper, never()).insert(any(PatientAccount.class));
        verify(patientMapper, never()).insert(any(Patient.class));
    }

    @Test
    void registerRejectsExistingDocumentNumber() {
        when(accountMapper.selectByLoginName("张三")).thenReturn(null);
        when(accountMapper.selectByName("张三")).thenReturn(List.of());
        Patient existing = new Patient();
        existing.setId(4L);
        existing.setDocumentType("ID_CARD");
        existing.setDocumentNo("11010119900101123X");
        when(patientMapper.selectByDocument("ID_CARD", "11010119900101123X")).thenReturn(existing);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.register(validCommand()));

        assertEquals("account.documentNo.exists", ex.getMessageKey());
        verify(accountMapper, never()).insert(any(PatientAccount.class));
        verify(patientMapper, never()).insert(any(Patient.class));
    }

    @Test
    void registerRequiresDocumentPhoneAndGender() {
        PublicRegisterCommand noDocument = new PublicRegisterCommand(null, "Test@123456", "张三",
                "13800138000", null, "ID_CARD", " ", "MALE", null);
        PublicRegisterCommand noPhone = new PublicRegisterCommand(null, "Test@123456", "张三",
                " ", null, "ID_CARD", "110101199001011230", "MALE", null);
        PublicRegisterCommand noGender = new PublicRegisterCommand(null, "Test@123456", "张三",
                "13800138000", null, "ID_CARD", "110101199001011230", " ", null);

        assertEquals("account.documentNo.required",
                assertThrows(BusinessException.class, () -> service.register(noDocument)).getMessageKey());
        assertEquals("account.phone.required",
                assertThrows(BusinessException.class, () -> service.register(noPhone)).getMessageKey());
        assertEquals("account.gender.required",
                assertThrows(BusinessException.class, () -> service.register(noGender)).getMessageKey());
        verify(accountMapper, never()).insert(any(PatientAccount.class));
    }

    @Test
    void loginFallsBackToUniqueRealNameForLegacyAccount() {
        PatientAccount legacy = new PatientAccount();
        legacy.setId(6L);
        legacy.setLoginName("lcj666");
        legacy.setName("李春江");
        legacy.setPasswordHash(PasswordHasher.hash("OldPass@123"));
        legacy.setStatus("ENABLED");
        when(accountMapper.selectByLoginName("李春江")).thenReturn(null);
        when(accountMapper.selectByName("李春江")).thenReturn(List.of(legacy));
        UserPreference preference = new UserPreference();
        preference.setPatientAccountId(6L);
        preference.setLanguage("zh-CN");
        preference.setTheme("light");
        preference.setFontSize("standard");
        preference.setElderlyMode(false);
        when(preferenceMapper.selectByAccountId(6L)).thenReturn(preference);
        when(sessionService.issue(6L, AuthPrincipal.CHANNEL_PUBLIC)).thenReturn("legacy-token");

        PublicLoginVO result = service.login(new PublicLoginCommand("李春江", "OldPass@123"));

        assertNotNull(result);
        assertEquals("legacy-token", result.token());
        assertEquals("lcj666", result.account().loginName());
        assertEquals("李春江", result.account().name());
        verify(accountMapper).updateLastLogin(eq(6L), any(LocalDateTime.class));
        verify(p1bAppService).settleDueNoShows();
    }

    @Test
    void loginRejectsWrongPasswordForLegacyNameFallback() {
        PatientAccount legacy = new PatientAccount();
        legacy.setId(6L);
        legacy.setLoginName("lcj666");
        legacy.setName("李春江");
        legacy.setPasswordHash(PasswordHasher.hash("OldPass@123"));
        legacy.setStatus("ENABLED");
        when(accountMapper.selectByLoginName("李春江")).thenReturn(null);
        when(accountMapper.selectByName("李春江")).thenReturn(List.of(legacy));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.login(new PublicLoginCommand("李春江", "WrongPass")));

        assertEquals("auth.public.invalidCredentials", ex.getMessageKey());
        verify(accountMapper, never()).updateLastLogin(any(), any());
        verify(sessionService, never()).issue(any(), any());
    }

    @Test
    void forgotPasswordResetsPasswordWithoutVerificationAndRevokesSessions() {
        PatientAccount account = new PatientAccount();
        account.setId(7L);
        account.setLoginName("public01");
        account.setStatus("ENABLED");
        account.setPasswordHash(PasswordHasher.hash("OldPass@123"));
        when(accountMapper.selectByLoginName("public01")).thenReturn(account);

        service.resetPassword(new ForgotPasswordCommand(" public01 ", "NewPass@456"));

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(accountMapper).updatePassword(eq(7L), hashCaptor.capture());
        assertFalse("NewPass@456".equals(hashCaptor.getValue()));
        assertTrue(PasswordHasher.matches("NewPass@456", hashCaptor.getValue()));
        verify(sessionService).revokeAccountSessions(7L, AuthPrincipal.CHANNEL_PUBLIC);
    }

    @Test
    void forgotPasswordRejectsUnknownDisabledAndInvalidPasswords() {
        when(accountMapper.selectByLoginName("nobody")).thenReturn(null);
        when(accountMapper.selectByName("nobody")).thenReturn(List.of());
        BusinessException notFound = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("nobody", "NewPass@456")));
        assertEquals("account.notFound", notFound.getMessageKey());
        assertEquals(400, notFound.getStatus());

        PatientAccount disabled = new PatientAccount();
        disabled.setId(8L);
        disabled.setLoginName("disabled01");
        disabled.setStatus("DISABLED");
        when(accountMapper.selectByLoginName("disabled01")).thenReturn(disabled);
        BusinessException disabledEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("disabled01", "NewPass@456")));
        assertEquals("auth.account.disabled", disabledEx.getMessageKey());

        BusinessException shortEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("public01", "12345")));
        assertEquals("account.password.tooShort", shortEx.getMessageKey());
        BusinessException longEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("public01", "a".repeat(65))));
        assertEquals("account.password.tooLong", longEx.getMessageKey());
        BusinessException blankEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("  ", "NewPass@456")));
        assertEquals("account.notFound", blankEx.getMessageKey());
        verify(accountMapper, never()).updatePassword(any(), any());
        verify(sessionService, never()).revokeAccountSessions(any(), any());
    }
}
