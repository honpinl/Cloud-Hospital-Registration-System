package com.neusoft.his.vo;

/** 模拟短信发送记录（公众只能看本人账号）；附带关联挂号所属院区（可能为空）。 */
public record SmsNotificationVO(Long id, String notificationNo, Long registrationId, String recipientPhoneMask,
                                String templateCode, String language, String content, String status, String provider,
                                String simulatedSentAt, Long hospitalId, String hospitalNameZh, String hospitalNameEn) {
}
