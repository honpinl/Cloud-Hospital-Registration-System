package com.neusoft.his.dto;

/** 医保卡模拟读卡场景；只允许成功或失败，不接真实设备。 */
public record MedicalCardReadCommand(String scenario) {
}
