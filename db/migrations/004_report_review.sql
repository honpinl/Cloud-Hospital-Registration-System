-- 004_report_review
-- A1报告版本、审核发布与异常回传（原地增量，不清业务数据）。
-- status: DRAFT -> SUBMITTED -> RETURNED（终态，可另建新版本）
--                       \-> PUBLISHED -> SUPERSEDED（被更新版本替代）
-- 一个医技单同时最多一个草稿/待审版本、最多一个已发布版本（生成列 + 唯一索引）。

CREATE TABLE IF NOT EXISTS tech_report_version (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    tech_order_id         BIGINT        NOT NULL,
    version_no            INT           NOT NULL,
    status                VARCHAR(20)   NOT NULL,
    report_title          VARCHAR(200)  NOT NULL,
    findings              TEXT          NOT NULL,
    conclusion            TEXT          NOT NULL,
    structured_json       TEXT          NOT NULL,
    created_by            BIGINT        NOT NULL,
    created_at            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by            BIGINT        NOT NULL,
    updated_at            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    submitted_by          BIGINT        NULL,
    submitted_at          DATETIME      NULL,
    reviewed_by           BIGINT        NULL,
    reviewed_at           DATETIME      NULL,
    review_comment        VARCHAR(500)  NULL,
    published_by          BIGINT        NULL,
    published_at          DATETIME      NULL,
    active_key            BIGINT GENERATED ALWAYS AS (CASE WHEN status IN ('DRAFT','SUBMITTED') THEN tech_order_id ELSE NULL END) STORED,
    published_key         BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'PUBLISHED' THEN tech_order_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_order_version (tech_order_id, version_no),
    UNIQUE KEY uk_report_active_order (active_key),
    UNIQUE KEY uk_report_published_order (published_key),
    KEY idx_report_order_status (tech_order_id, status),
    CONSTRAINT fk_report_order FOREIGN KEY (tech_order_id) REFERENCES tech_order (id),
    CONSTRAINT fk_report_creator FOREIGN KEY (created_by) REFERENCES staff_account (id),
    CONSTRAINT fk_report_submitter FOREIGN KEY (submitted_by) REFERENCES staff_account (id),
    CONSTRAINT fk_report_reviewer FOREIGN KEY (reviewed_by) REFERENCES staff_account (id),
    CONSTRAINT fk_report_publisher FOREIGN KEY (published_by) REFERENCES staff_account (id),
    CONSTRAINT chk_report_status CHECK (status IN ('DRAFT','SUBMITTED','RETURNED','PUBLISHED','SUPERSEDED')),
    CONSTRAINT chk_report_version CHECK (version_no > 0)
) ENGINE = InnoDB COMMENT = 'A1结构化报告版本：草稿/审核/退回/发布/替代历史不可覆盖';

CREATE TABLE IF NOT EXISTS tech_report_event (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    report_id       BIGINT       NOT NULL,
    tech_order_id   BIGINT       NOT NULL,
    action          VARCHAR(30)  NOT NULL,
    from_status     VARCHAR(20)  NULL,
    to_status       VARCHAR(20)  NULL,
    operator_id     BIGINT       NOT NULL,
    operator_role   VARCHAR(30)  NOT NULL,
    note            VARCHAR(500) NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_report_event_report (report_id, id),
    CONSTRAINT fk_report_event_report FOREIGN KEY (report_id) REFERENCES tech_report_version (id),
    CONSTRAINT fk_report_event_operator FOREIGN KEY (operator_id) REFERENCES staff_account (id)
) ENGINE = InnoDB COMMENT = 'A1报告审核发布只追加审计';

CREATE TABLE IF NOT EXISTS tech_report_alert (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    report_id           BIGINT       NOT NULL,
    tech_order_id       BIGINT       NOT NULL,
    ordered_doctor_id   BIGINT       NOT NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    disposition         VARCHAR(500) NULL,
    acknowledged_by     BIGINT       NULL,
    acknowledged_at     DATETIME     NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_alert_report (report_id),
    KEY idx_report_alert_doctor (ordered_doctor_id, status, id),
    CONSTRAINT fk_report_alert_report FOREIGN KEY (report_id) REFERENCES tech_report_version (id),
    CONSTRAINT fk_report_alert_order FOREIGN KEY (tech_order_id) REFERENCES tech_order (id),
    CONSTRAINT fk_report_alert_doctor FOREIGN KEY (ordered_doctor_id) REFERENCES staff_account (id),
    CONSTRAINT fk_report_alert_ack_by FOREIGN KEY (acknowledged_by) REFERENCES staff_account (id),
    CONSTRAINT chk_report_alert_status CHECK (status IN ('PENDING','ACKNOWLEDGED'))
) ENGINE = InnoDB COMMENT = 'A1危急值报告返回开单医生确认处置的待办';

-- 报告中心菜单：三个执行域医生负责编写，开单门诊医生负责审核发布与异常确认。
UPDATE staff_role
SET menu_codes = CASE WHEN menu_codes IS NULL OR TRIM(menu_codes) = '' THEN 'reports.center' ELSE CONCAT(menu_codes, ',reports.center') END
WHERE role_code IN ('OUTPATIENT_DOCTOR','CHECK_DOCTOR','LAB_DOCTOR','TREATMENT_DOCTOR')
  AND FIND_IN_SET('reports.center', COALESCE(menu_codes, '')) = 0;
