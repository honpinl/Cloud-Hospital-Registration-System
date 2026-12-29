package com.neusoft.his.vo;

/** 已发药处方的患者可读用药信息；只含用法用量快照，不含内部审核/价格字段。 */
public record AftercareMedicationVO(
        String drugName,
        String specification,
        Integer quantity,
        String usageMethod,
        String dosage,
        String frequency,
        Integer days
) {
}
