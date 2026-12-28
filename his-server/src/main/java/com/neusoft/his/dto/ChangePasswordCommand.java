package com.neusoft.his.dto;

public record ChangePasswordCommand(String oldPassword, String newPassword) {
}
