package com.neusoft.his.auth;

import com.neusoft.his.common.enums.RoleCode;

import java.util.List;

/** 已认证主体：员工(STAFF) 或 公众账号(PUBLIC)，两类通道互不相通。 */
public class AuthPrincipal {

    public static final String CHANNEL_STAFF = "STAFF";
    public static final String CHANNEL_PUBLIC = "PUBLIC";

    private final Long id;
    private final String loginName;
    private final String displayName;
    private final String channel;
    private final RoleCode roleCode;
    private final Long departmentId;
    private final List<String> menus;

    public AuthPrincipal(Long id, String loginName, String displayName, String channel,
                         RoleCode roleCode, Long departmentId, List<String> menus) {
        this.id = id;
        this.loginName = loginName;
        this.displayName = displayName;
        this.channel = channel;
        this.roleCode = roleCode;
        this.departmentId = departmentId;
        this.menus = menus == null ? List.of() : menus;
    }

    public boolean isStaff() {
        return CHANNEL_STAFF.equals(channel);
    }

    public boolean isPublic() {
        return CHANNEL_PUBLIC.equals(channel);
    }

    public boolean hasRole(RoleCode expected) {
        return isStaff() && roleCode == expected;
    }

    public Long getId() { return id; }
    public String getLoginName() { return loginName; }
    public String getDisplayName() { return displayName; }
    public String getChannel() { return channel; }
    public RoleCode getRoleCode() { return roleCode; }
    public Long getDepartmentId() { return departmentId; }
    public List<String> getMenus() { return menus; }
}
