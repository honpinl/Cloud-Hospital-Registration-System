package com.neusoft.his.dto;

/** A1报告中的一项小结构：项目、结果、单位/参考范围、异常级别。 */
public record ReportRowCommand(String itemName, String resultText, String unit,
                               String referenceRange, String abnormalFlag) {
}
