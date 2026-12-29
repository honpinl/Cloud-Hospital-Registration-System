package com.neusoft.his.vo;

public record ReportEventVO(Long id, String action, String fromStatus, String toStatus,
                            String operatorRole, String note, String createdAt) {
}
