package com.neusoft.his.auth;

import com.neusoft.his.common.BusinessException;

/** 当前请求的已认证主体（由 AuthInterceptor 设置，请求结束后清理）。 */
public final class AuthContext {

    private static final ThreadLocal<AuthPrincipal> CURRENT = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(AuthPrincipal principal) {
        CURRENT.set(principal);
    }

    public static AuthPrincipal get() {
        return CURRENT.get();
    }

    public static AuthPrincipal requireStaff() {
        AuthPrincipal p = CURRENT.get();
        if (p == null || !p.isStaff()) {
            throw BusinessException.unauthorized("auth.staff.required");
        }
        return p;
    }

    public static AuthPrincipal requirePublic() {
        AuthPrincipal p = CURRENT.get();
        if (p == null || !p.isPublic()) {
            throw BusinessException.unauthorized("auth.public.required");
        }
        return p;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
