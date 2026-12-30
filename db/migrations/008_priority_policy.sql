-- 008_priority_policy
-- P2 FR-23 教学模拟：患者自述优待类型，提交对应模拟申请后立即自动通过。
-- 不接政府/证件核验、无工作人员审核、不联动收费减免或排队优先级。
-- 008 避让A1报告迁移007、真实医院预约迁移006；只新增表，不改既有患者/挂号/收费表。

CREATE TABLE IF NOT EXISTS patient_priority_application (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    application_no           VARCHAR(40)  NOT NULL,
    patient_id               BIGINT       NOT NULL,
    applicant_account_id     BIGINT       NOT NULL,
    policy_code              VARCHAR(30)  NOT NULL,
    policy_name_zh           VARCHAR(80)  NOT NULL,
    policy_name_en           VARCHAR(120) NOT NULL,
    condition_snapshot_zh    VARCHAR(300) NOT NULL,
    condition_snapshot_en    VARCHAR(400) NOT NULL,
    declared_statement       VARCHAR(500) NOT NULL,
    declaration_confirmed    TINYINT(1)   NOT NULL,
    approval_mode            VARCHAR(40)  NOT NULL,
    status                   VARCHAR(20)  NOT NULL,
    submitted_at             DATETIME     NOT NULL,
    ended_at                 DATETIME     NULL,
    active_patient_id        BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'APPROVED' THEN patient_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_priority_application_no (application_no),
    UNIQUE KEY uk_priority_active_patient (active_patient_id),
    KEY idx_priority_patient_history (patient_id, submitted_at, id),
    KEY idx_priority_account_history (applicant_account_id, submitted_at),
    CONSTRAINT fk_priority_application_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
    CONSTRAINT fk_priority_application_account FOREIGN KEY (applicant_account_id) REFERENCES patient_account (id),
    CONSTRAINT chk_priority_application_status CHECK (status IN ('APPROVED','REPLACED','WITHDRAWN')),
    CONSTRAINT chk_priority_declaration_confirmed CHECK (declaration_confirmed = 1),
    CONSTRAINT chk_priority_approval_mode CHECK (approval_mode = 'TEACHING_IMMEDIATE_AUTO')
) ENGINE = InnoDB COMMENT = 'P2优待政策教学模拟申请：提交即自动通过，每人同一时间最多一个当前类型';

CREATE TABLE IF NOT EXISTS patient_priority_event (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    application_id       BIGINT       NOT NULL,
    patient_id           BIGINT       NOT NULL,
    action               VARCHAR(30)  NOT NULL,
    from_status          VARCHAR(20)  NULL,
    to_status            VARCHAR(20)  NOT NULL,
    actor_account_id     BIGINT       NOT NULL,
    note                 VARCHAR(500) NULL,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_priority_event_application (application_id, id),
    KEY idx_priority_event_patient (patient_id, id),
    CONSTRAINT fk_priority_event_application FOREIGN KEY (application_id) REFERENCES patient_priority_application (id),
    CONSTRAINT fk_priority_event_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
    CONSTRAINT fk_priority_event_actor FOREIGN KEY (actor_account_id) REFERENCES patient_account (id)
) ENGINE = InnoDB COMMENT = 'P2优待政策申请只追加事件：自动通过/被改选替代/本人撤回';
