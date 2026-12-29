package com.neusoft.his.vo;

import java.util.List;

/** 院区详情：基础信息 + 按发布时间倒序的院区消息/公告。 */
public record HospitalDetailVO(HospitalVO hospital, List<HospitalAnnouncementVO> announcements) {
}
