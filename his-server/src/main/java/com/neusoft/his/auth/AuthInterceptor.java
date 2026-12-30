package com.neusoft.his.auth;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.AccountStatus;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.domain.PatientAccount;
import com.neusoft.his.domain.StaffAccount;
import com.neusoft.his.mapper.PatientAccountMapper;
import com.neusoft.his.mapper.StaffAccountMapper;
import com.neusoft.his.support.LanguageContext;
import com.neusoft.his.support.MessageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.List;

/** 统一认证与角色拦截：/api/staff/** 只接受员工令牌；标注 @RequirePublic 的公众接口只接受公众令牌。 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthSessionService sessionService;
    private final StaffAccountMapper staffAccountMapper;
    private final PatientAccountMapper patientAccountMapper;
    private final MessageService messageService;

    public AuthInterceptor(AuthSessionService sessionService, StaffAccountMapper staffAccountMapper,
                           PatientAccountMapper patientAccountMapper, MessageService messageService) {
        this.sessionService = sessionService;
        this.staffAccountMapper = staffAccountMapper;
        this.patientAccountMapper = patientAccountMapper;
        this.messageService = messageService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String lang = request.getHeader("X-Language");
        if (lang == null || lang.isBlank()) {
            lang = request.getHeader("Accept-Language");
        }
        LanguageContext.set(lang);
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        String path = request.getRequestURI();
        try {
            if (path.startsWith("/api/staff/")) {
                if (path.equals("/api/staff/auth/login") || path.equals("/api/staff/auth/forgot-password")) {
                    return true;
                }
                authenticateStaff(request, handlerMethod, path);
                return true;
            }
            if (path.startsWith("/api/public/")) {
                boolean requirePublic = handlerMethod.hasMethodAnnotation(RequirePublic.class)
                        || handlerMethod.getBeanType().isAnnotationPresent(RequirePublic.class);
                if (requirePublic) {
                    authenticatePublic(request);
                }
                return true;
            }
            return true;
        } catch (BusinessException e) {
            writeError(response, e.getStatus(), messageService.resolve(e.getMessageKey(), e.getArgs()));
            return false;
        }
    }

    private void authenticateStaff(HttpServletRequest request, HandlerMethod handlerMethod, String path) {
        AuthSessionService.TokenRef ref = sessionService.resolve(extractToken(request));
        if (ref == null || !AuthPrincipal.CHANNEL_STAFF.equals(ref.channel())) {
            throw BusinessException.unauthorized("auth.staff.required");
        }
        StaffAccount account = staffAccountMapper.selectById(ref.accountId());
        if (account == null) {
            throw BusinessException.unauthorized("auth.token.invalid");
        }
        if (!Boolean.TRUE.equals(account.getEnabled())) {
            throw BusinessException.unauthorized("auth.account.disabled");
        }
        RoleCode roleCode = RoleCode.valueOf(account.getRoleCode());
        List<String> menus = account.getMenuCodes() == null || account.getMenuCodes().isBlank()
                ? List.of()
                : Arrays.stream(account.getMenuCodes().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        AuthPrincipal principal = new AuthPrincipal(account.getId(), account.getLoginName(), account.getNameZh(),
                AuthPrincipal.CHANNEL_STAFF, roleCode, account.getDepartmentId(), menus);

        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole != null && Arrays.stream(requireRole.value()).noneMatch(r -> r == roleCode)) {
            throw BusinessException.forbidden("auth.forbidden.role");
        }
        // 管理接口默认仅 ROOT；防止遗漏注解导致越权
        if (path.startsWith("/api/staff/admin/") && roleCode != RoleCode.ROOT) {
            throw BusinessException.forbidden("auth.forbidden.role");
        }
        AuthContext.set(principal);
    }

    private void authenticatePublic(HttpServletRequest request) {
        AuthSessionService.TokenRef ref = sessionService.resolve(extractToken(request));
        if (ref == null || !AuthPrincipal.CHANNEL_PUBLIC.equals(ref.channel())) {
            throw BusinessException.unauthorized("auth.public.required");
        }
        PatientAccount account = patientAccountMapper.selectById(ref.accountId());
        if (account == null) {
            throw BusinessException.unauthorized("auth.token.invalid");
        }
        if (!AccountStatus.ENABLED.name().equals(account.getStatus())) {
            throw BusinessException.unauthorized("auth.account.disabled");
        }
        AuthPrincipal principal = new AuthPrincipal(account.getId(), account.getLoginName(), account.getName(),
                AuthPrincipal.CHANNEL_PUBLIC, null, null, List.of());
        AuthContext.set(principal);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return null;
    }

    private void writeError(HttpServletResponse response, int status, String msg) throws java.io.IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        String escaped = msg == null ? "" : msg.replace("\\", "\\\\").replace("\"", "\\\"");
        response.getWriter().write("{\"list\":[],\"totalCount\":0,\"msg\":\"" + escaped + "\",\"status\":" + status + "}");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
        LanguageContext.clear();
    }
}
