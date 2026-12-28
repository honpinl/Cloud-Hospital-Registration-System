package com.neusoft.his.vo;

import java.util.List;

public record RoleVO(Long id, String roleCode, String nameZh, String nameEn, List<String> menuCodes) {
}
