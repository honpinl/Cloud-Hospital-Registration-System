package com.neusoft.his.dto;

/** confirmDuplicate：仅在同日重复挂号提示已经展示给用户且用户确认继续时为true；旧调用方不传时默认拒绝歧义提交。 */
public record RegisterCommand(Long patientId, Long scheduleId, String language, Boolean confirmDuplicate) {
}
