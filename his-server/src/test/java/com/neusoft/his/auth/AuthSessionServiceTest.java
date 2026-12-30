package com.neusoft.his.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class AuthSessionServiceTest {

    @Test
    void revokeAccountSessionsOnlyRemovesMatchingAccountAndChannel() {
        AuthSessionService sessions = new AuthSessionService();
        String publicA1 = sessions.issue(1L, AuthPrincipal.CHANNEL_PUBLIC);
        String publicA2 = sessions.issue(1L, AuthPrincipal.CHANNEL_PUBLIC);
        String staffA1 = sessions.issue(1L, AuthPrincipal.CHANNEL_STAFF);
        String publicB = sessions.issue(2L, AuthPrincipal.CHANNEL_PUBLIC);

        sessions.revokeAccountSessions(1L, AuthPrincipal.CHANNEL_PUBLIC);

        assertNull(sessions.resolve(publicA1));
        assertNull(sessions.resolve(publicA2));
        assertNotNull(sessions.resolve(staffA1));
        assertNotNull(sessions.resolve(publicB));
    }
}
