package com.neusoft.his.vo;

public record AftercarePublishedSummaryVO(
        Long summaryId, Integer versionNo, String title, String summaryText, String adviceText,
        String followupNote, String publishedAt
) {}
