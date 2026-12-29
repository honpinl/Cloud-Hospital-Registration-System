package com.neusoft.his.vo;

/** 院区公告/停诊通知/就医指南。 */
public record HospitalAnnouncementVO(Long id, String category, String titleZh, String titleEn,
                                     String contentZh, String contentEn, String publishedAt) {
}
