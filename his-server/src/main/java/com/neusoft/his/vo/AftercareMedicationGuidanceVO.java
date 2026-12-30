package com.neusoft.his.vo;

import java.util.List;

public record AftercareMedicationGuidanceVO(
        String generalNoteZh, String generalNoteEn, String templateVersion, List<ItemVO> items
) {
    public record ItemVO(String drugName, String specification, String usageMethod, String dosage,
                         String frequency, Integer days, String noteZh, String noteEn) {}
}
