package com.neusoft.his.app;

import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.auth.AuthSessionService;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.StaffAccount;
import com.neusoft.his.dto.ForgotPasswordCommand;
import com.neusoft.his.mapper.StaffAccountMapper;
import com.neusoft.his.support.PasswordHasher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffAuthAppServiceTest {

    @Mock private StaffAccountMapper staffAccountMapper;
    @Mock private AuthSessionService sessionService;
    @InjectMocks private StaffAuthAppService service;

    @Test
    void forgotPasswordResetsEnabledStaffAndRevokesSessions() {
        StaffAccount account = new StaffAccount();
        account.setId(3L);
        account.setLoginName("reg01");
        account.setEnabled(true);
        account.setPasswordHash(PasswordHasher.hash("OldPass@123"));
        when(staffAccountMapper.selectByLoginName("reg01")).thenReturn(account);

        service.resetPassword(new ForgotPasswordCommand(" reg01 ", "NewStaff@456"));

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(staffAccountMapper).updatePassword(eq(3L), hashCaptor.capture());
        assertFalse("NewStaff@456".equals(hashCaptor.getValue()));
        assertTrue(PasswordHasher.matches("NewStaff@456", hashCaptor.getValue()));
        verify(sessionService).revokeAccountSessions(3L, AuthPrincipal.CHANNEL_STAFF);
    }

    @Test
    void forgotPasswordRejectsUnknownDisabledAndInvalidPasswords() {
        when(staffAccountMapper.selectByLoginName("nobody")).thenReturn(null);
        BusinessException notFound = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("nobody", "NewPass@456")));
        assertEquals("account.notFound", notFound.getMessageKey());
        assertEquals(400, notFound.getStatus());

        StaffAccount disabled = new StaffAccount();
        disabled.setId(4L);
        disabled.setLoginName("disabled01");
        disabled.setEnabled(false);
        when(staffAccountMapper.selectByLoginName("disabled01")).thenReturn(disabled);
        BusinessException disabledEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("disabled01", "NewPass@456")));
        assertEquals("auth.account.disabled", disabledEx.getMessageKey());

        BusinessException shortEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("reg01", "12345")));
        assertEquals("account.password.tooShort", shortEx.getMessageKey());
        BusinessException longEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("reg01", "a".repeat(65))));
        assertEquals("account.password.tooLong", longEx.getMessageKey());
        BusinessException blankEx = assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordCommand("  ", "NewPass@456")));
        assertEquals("account.notFound", blankEx.getMessageKey());

        verify(staffAccountMapper, never()).updatePassword(any(), any());
        verify(sessionService, never()).revokeAccountSessions(any(), any());
    }
}
