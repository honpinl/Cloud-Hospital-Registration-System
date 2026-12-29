package com.neusoft.his.app;

import com.neusoft.his.auth.AuthContext;
import com.neusoft.his.auth.AuthPrincipal;
import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.enums.BusinessObjectType;
import com.neusoft.his.common.enums.OperatorType;
import com.neusoft.his.common.enums.RoleCode;
import com.neusoft.his.domain.Department;
import com.neusoft.his.domain.Role;
import com.neusoft.his.domain.StaffAccount;
import com.neusoft.his.dto.ResetPasswordCommand;
import com.neusoft.his.dto.StaffAccountCommand;
import com.neusoft.his.dto.UpdateRoleMenusCommand;
import com.neusoft.his.mapper.DepartmentMapper;
import com.neusoft.his.mapper.RoleMapper;
import com.neusoft.his.mapper.StaffAccountMapper;
import com.neusoft.his.support.DateFormats;
import com.neusoft.his.support.NoGenerator;
import com.neusoft.his.support.PasswordHasher;
import com.neusoft.his.support.RoleMenus;
import com.neusoft.his.vo.DepartmentVO;
import com.neusoft.his.vo.RoleVO;
import com.neusoft.his.vo.StaffAccountVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/** ROOT 员工账号与角色菜单管理（FR-27）。root 只做系统管理，不包含任何临床/收费业务动作。 */
@Service
public class StaffAccountAdminAppService {

    private final StaffAccountMapper staffAccountMapper;
    private final RoleMapper roleMapper;
    private final DepartmentMapper departmentMapper;
    private final NoGenerator noGenerator;
    private final BusinessLogService businessLogService;

    public StaffAccountAdminAppService(StaffAccountMapper staffAccountMapper, RoleMapper roleMapper,
                                      DepartmentMapper departmentMapper, NoGenerator noGenerator,
                                      BusinessLogService businessLogService) {
        this.staffAccountMapper = staffAccountMapper;
        this.roleMapper = roleMapper;
        this.departmentMapper = departmentMapper;
        this.noGenerator = noGenerator;
        this.businessLogService = businessLogService;
    }

    public List<RoleVO> listRoles() {
        return roleMapper.listAll().stream().map(StaffAccountAdminAppService::toRoleVO).toList();
    }

    @Transactional
    public RoleVO updateRoleMenus(Long roleId, UpdateRoleMenusCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw BusinessException.badRequest("role.notFound");
        }
        List<String> codes = command == null || command.menuCodes() == null ? List.of() : command.menuCodes();
        for (String code : codes) {
            if (!RoleMenus.ALL_SET.contains(code)) {
                throw BusinessException.badRequest("role.menu.invalid");
            }
        }
        String joined = String.join(",", codes.stream().distinct().toList());
        roleMapper.updateMenuCodes(roleId, joined);
        businessLogService.log(BusinessObjectType.STAFF_ACCOUNT, roleId, "ROLE_MENU_UPDATE", role.getMenuCodes(), joined,
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, null,
                null, "roleCode=" + role.getRoleCode());
        return toRoleVO(roleMapper.selectById(roleId));
    }

    public List<DepartmentVO> listDepartments() {
        return departmentMapper.listAll().stream()
                .map(d -> new DepartmentVO(d.getId(), d.getDeptCode(), d.getDeptType(), d.getNameZh(), d.getNameEn(),
                        d.getSpecialtyId(), d.getRealHospitalId(), d.getRealDepartmentId(), null, null))
                .toList();
    }

    public List<StaffAccountVO> listStaff(String keyword, String roleCode) {
        return staffAccountMapper.list(trimToNull(keyword), trimToNull(roleCode)).stream()
                .map(StaffAccountAdminAppService::toStaffVO).toList();
    }

    @Transactional
    public StaffAccountVO createStaff(StaffAccountCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        if (command == null || isBlank(command.loginName()) || isBlank(command.nameZh())) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        if (command.password() == null || command.password().length() < 6) {
            throw BusinessException.badRequest("account.password.tooShort");
        }
        String staffNo = isBlank(command.staffNo()) ? noGenerator.nextStaffNo() : command.staffNo().trim();
        String loginName = command.loginName().trim();
        if (staffAccountMapper.countByLoginNameOrStaffNo(loginName, staffNo) > 0) {
            throw BusinessException.badRequest("staff.loginName.exists");
        }
        Role role = validateRoleAndDepartment(command.roleId(), command.departmentId(), RoleCode.ROOT);
        StaffAccount account = new StaffAccount();
        account.setStaffNo(staffNo);
        account.setLoginName(loginName);
        account.setPasswordHash(PasswordHasher.hash(command.password()));
        account.setNameZh(command.nameZh().trim());
        account.setNameEn(isBlank(command.nameEn()) ? command.nameZh().trim() : command.nameEn().trim());
        account.setRoleId(role.getId());
        account.setDepartmentId(command.departmentId());
        account.setEnabled(command.enabled() == null || command.enabled());
        staffAccountMapper.insert(account);
        businessLogService.log(BusinessObjectType.STAFF_ACCOUNT, account.getId(), "CREATE", null, "ENABLED",
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, null, null,
                "loginName=" + loginName + ",role=" + role.getRoleCode());
        return toStaffVO(staffAccountMapper.selectById(account.getId()));
    }

    @Transactional
    public StaffAccountVO updateStaff(Long id, StaffAccountCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        StaffAccount existing = staffAccountMapper.selectById(id);
        if (existing == null) {
            throw BusinessException.badRequest("staff.notFound");
        }
        if (command == null) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        String loginName = isBlank(command.loginName()) ? existing.getLoginName() : command.loginName().trim();
        StaffAccount sameLogin = staffAccountMapper.selectByLoginName(loginName);
        if (sameLogin != null && !sameLogin.getId().equals(id)) {
            throw BusinessException.badRequest("staff.loginName.exists");
        }
        Role role = validateRoleAndDepartment(command.roleId() == null ? existing.getRoleId() : command.roleId(),
                command.departmentId(), RoleCode.ROOT);
        boolean enabled = command.enabled() == null ? Boolean.TRUE.equals(existing.getEnabled()) : command.enabled();
        if (id.equals(operator.getId()) && !enabled) {
            throw BusinessException.badRequest("generic.badRequest");
        }
        existing.setLoginName(loginName);
        existing.setNameZh(isBlank(command.nameZh()) ? existing.getNameZh() : command.nameZh().trim());
        existing.setNameEn(isBlank(command.nameEn()) ? existing.getNameEn() : command.nameEn().trim());
        existing.setRoleId(role.getId());
        existing.setDepartmentId(command.departmentId());
        existing.setEnabled(enabled);
        staffAccountMapper.update(existing);
        businessLogService.log(BusinessObjectType.STAFF_ACCOUNT, id, "UPDATE", null, enabled ? "ENABLED" : "DISABLED",
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, null, null,
                "loginName=" + loginName + ",role=" + role.getRoleCode());
        return toStaffVO(staffAccountMapper.selectById(id));
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordCommand command) {
        AuthPrincipal operator = AuthContext.requireStaff();
        StaffAccount existing = staffAccountMapper.selectById(id);
        if (existing == null) {
            throw BusinessException.badRequest("staff.notFound");
        }
        if (command == null || command.newPassword() == null || command.newPassword().length() < 6) {
            throw BusinessException.badRequest("account.password.tooShort");
        }
        staffAccountMapper.updatePassword(id, PasswordHasher.hash(command.newPassword()));
        businessLogService.log(BusinessObjectType.STAFF_ACCOUNT, id, "RESET_PASSWORD", null, null,
                OperatorType.STAFF, operator.getId(), operator.getDisplayName(), null, null, null, null,
                "loginName=" + existing.getLoginName());
    }

    private Role validateRoleAndDepartment(Long roleId, Long departmentId, RoleCode rootCode) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw BusinessException.badRequest("staff.role.notFound");
        }
        RoleCode code = RoleCode.valueOf(role.getRoleCode());
        if (code == rootCode) {
            return role;
        }
        if (departmentId == null) {
            throw BusinessException.badRequest("staff.department.required");
        }
        Department department = departmentMapper.selectById(departmentId);
        if (department == null) {
            throw BusinessException.badRequest("staff.department.notFound");
        }
        return role;
    }

    private static RoleVO toRoleVO(Role role) {
        List<String> menus = role.getMenuCodes() == null || role.getMenuCodes().isBlank()
                ? List.of()
                : Arrays.stream(role.getMenuCodes().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return new RoleVO(role.getId(), role.getRoleCode(), role.getNameZh(), role.getNameEn(), menus);
    }

    private static StaffAccountVO toStaffVO(StaffAccount a) {
        return new StaffAccountVO(a.getId(), a.getStaffNo(), a.getLoginName(), a.getNameZh(), a.getNameEn(),
                a.getRoleId(), a.getRoleCode(), a.getRoleNameZh(), a.getRoleNameEn(), a.getDepartmentId(),
                a.getDepartmentNameZh(), a.getDepartmentNameEn(), Boolean.TRUE.equals(a.getEnabled()),
                DateFormats.format(a.getCreatedAt()));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
