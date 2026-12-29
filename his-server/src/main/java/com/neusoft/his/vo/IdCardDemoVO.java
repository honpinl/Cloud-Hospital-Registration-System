package com.neusoft.his.vo;

/** FR-35 身份证模拟读卡：固定虚构教学数据，只用于填充窗口建档表单，不接真实读卡设备。 */
public record IdCardDemoVO(boolean demo, boolean success, String name, String documentType, String documentNo,
                           String phone, String gender, String birthDate, String addressZh, String addressEn,
                           String noticeKey) {
}
