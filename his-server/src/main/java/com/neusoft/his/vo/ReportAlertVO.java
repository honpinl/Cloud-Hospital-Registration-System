package com.neusoft.his.vo;

public record ReportAlertVO(
        Long id, Long reportId, Integer versionNo, String reportTitle, Long techOrderId, String orderNo,
        Long registrationId, String patientName, String techType, String status, String disposition,
        String createdAt, String acknowledgedAt
) {
}
