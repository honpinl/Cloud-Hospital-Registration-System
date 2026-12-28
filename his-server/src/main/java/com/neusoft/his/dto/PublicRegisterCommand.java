package com.neusoft.his.dto;

public record PublicRegisterCommand(String loginName, String password, String name, String phone, String email) {
}
