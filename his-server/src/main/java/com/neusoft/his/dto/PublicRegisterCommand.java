package com.neusoft.his.dto;

/**
 * 公众注册入参。
 * 账户名直接使用真实姓名 name 作为登录名（loginName 字段仅为旧客户端兼容保留，服务端忽略）。
 * 注册同时保存身份证/证件类型与号码、手机号、性别、可选出生日期和邮箱，并创建名下的首个实际就诊人档案。
 */
public record PublicRegisterCommand(String loginName, String password, String name, String phone, String email,
                                    String documentType, String documentNo, String gender, String birthDate) {
}
