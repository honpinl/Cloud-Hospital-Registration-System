package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.auth.AuthSessionService;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.domain.StaffAccount;
import com.neusoft.his.dto.ForgotPasswordCommand;
import com.neusoft.his.dto.StaffLoginCommand;
import com.neusoft.his.mapper.StaffAccountMapper;
import com.neusoft.his.support.PasswordHasher;
import com.neusoft.his.vo.StaffLoginVO;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/** 员工登录（FR-27）：停用账号不能登录；返回身份、角色与菜单编码。 */
@Service
public class StaffAuthAppService {

    private final StaffAccountMapper staffAccountMapper;
    private final AuthSessionService sessionService;

    public StaffAuthAppService(StaffAccountMapper staffAccountMapper, AuthSessionService sessionService) {
        this.staffAccountMapper = staffAccountMapper;
        this.sessionService = sessionService;
    }

    public StaffLoginVO login(StaffLoginCommand command) {
        if (command == null || isBlank(command.loginName()) || isBlank(command.password())) {
            throw BusinessException.badRequest("auth.staff.invalidCredentials");
        }
        StaffAccount account = staffAccountMapper.selectByLoginName(command.loginName().trim());
        if (account == null || !PasswordHasher.matches(command.password(), account.getPasswordHash())) {
            throw BusinessException.badRequest("auth.staff.invalidCredentials");
        }
        if (!Boolean.TRUE.equals(account.getEnabled())) {
            throw BusinessException.badRequest("auth.account.disabled");
        }
        String token = sessionService.issue(account.getId(), AuthPrincipal.CHANNEL_STAFF);
        return toVO(account, token);
    }

    public StaffLoginVO me() {
        AuthPrincipal principal = AuthContext.requireStaff();
        StaffAccount account = staffAccountMapper.selectById(principal.getId());
        if (account == null) {
            throw BusinessException.unauthorized("auth.token.invalid");
        }
        return toVO(account, null);
    }

    public void logout(String token) {
        sessionService.revoke(token);
    }

    /**
     * 忘记密码（教学演示）：无需短信/邮箱验证，凭登录名直接设置新密码。
     * 仅启用状态的员工账号可重置；成功后该账号已有登录令牌全部失效。
     */
    public void resetPassword(ForgotPasswordCommand command) {
        if (command == null || isBlank(command.loginName())) {
            throw BusinessException.badRequest("account.notFound");
        }
        if (command.newPassword() == null || command.newPassword().length() < 6) {
            throw BusinessException.badRequest("account.password.tooShort");
        }
        if (command.newPassword().length() > 64) {
            throw BusinessException.badRequest("account.password.tooLong");
        }
        StaffAccount account = staffAccountMapper.selectByLoginName(command.loginName().trim());
        if (account == null) {
            throw BusinessException.badRequest("account.notFound");
        }
        if (!Boolean.TRUE.equals(account.getEnabled())) {
            throw BusinessException.badRequest("auth.account.disabled");
        }
        staffAccountMapper.updatePassword(account.getId(), PasswordHasher.hash(command.newPassword()));
        sessionService.revokeAccountSessions(account.getId(), AuthPrincipal.CHANNEL_STAFF);
    }

    public static StaffLoginVO toVO(StaffAccount a, String token) {
        List<String> menus = a.getMenuCodes() == null || a.getMenuCodes().isBlank()
                ? List.of()
                : Arrays.stream(a.getMenuCodes().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return new StaffLoginVO(token, a.getId(), a.getStaffNo(), a.getLoginName(), a.getNameZh(), a.getNameEn(),
                a.getRoleCode(), a.getRoleNameZh(), a.getRoleNameEn(), a.getDepartmentId(),
                a.getDepartmentNameZh(), a.getDepartmentNameEn(), menus);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
