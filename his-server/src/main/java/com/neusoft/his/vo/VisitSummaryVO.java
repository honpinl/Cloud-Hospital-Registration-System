package com.neusoft.his.vo;

public record VisitSummaryVO(
        Long id, Long registrationId, String registrationNo, String patientName, String doctorName,
        String visitDate, String period, Integer versionNo, String status, String title, String summaryText,
        String adviceText, String followupNote, String createdAt, String updatedAt, String publishedAt
) {}
