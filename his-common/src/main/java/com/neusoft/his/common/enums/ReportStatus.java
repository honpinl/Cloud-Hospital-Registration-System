package com.neusoft.his.common.enums;

/** A1报告版本状态；独立于医技执行状态，不修改tech_order既有生命周期。 */
public enum ReportStatus {
    DRAFT, SUBMITTED, RETURNED, PUBLISHED, SUPERSEDED
}
