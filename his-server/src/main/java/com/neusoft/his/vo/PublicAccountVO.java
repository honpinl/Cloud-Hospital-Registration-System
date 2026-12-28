package com.neusoft.his.vo;

public record PublicAccountVO(Long id, String loginName, String name, String phoneMasked, String emailMasked, String status, PreferenceVO preference) {
}
