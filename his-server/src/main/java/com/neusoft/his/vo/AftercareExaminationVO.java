package com.neusoft.his.vo;

import java.util.List;

/** 已完成医技项目的只读名称清单；刻意不包含 resultContent/resultContentDraft。 */
public record AftercareExaminationVO(
        String orderNo,
        String techType,
        List<String> itemNames,
        String completedAt
) {
}
