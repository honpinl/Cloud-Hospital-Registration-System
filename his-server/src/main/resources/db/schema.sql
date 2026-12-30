-- ============================================================
-- 东软云医院挂号系统 数据库基线（MySQL 8.0.27，utf8mb4）
-- 命名依据：东软云医院挂号系统-命名与模型约定.md V1.2 第 8.3 节
-- 说明：本脚本会删除并重建 his_cloud 库内业务表，仅用于教学演示数据重置。
-- ============================================================

CREATE DATABASE IF NOT EXISTS his_cloud
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE his_cloud;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS schema_migration;
DROP TABLE IF EXISTS tech_report_alert;
DROP TABLE IF EXISTS tech_report_event;
DROP TABLE IF EXISTS tech_report_version;
DROP TABLE IF EXISTS patient_priority_event;
DROP TABLE IF EXISTS patient_priority_application;
DROP TABLE IF EXISTS patient_visit_summary;
DROP TABLE IF EXISTS prescription_guidance;
DROP TABLE IF EXISTS prescription_review;
DROP TABLE IF EXISTS replacement_offer;
DROP TABLE IF EXISTS no_show_record;
DROP TABLE IF EXISTS credit_ledger;
DROP TABLE IF EXISTS patient_credit;
DROP TABLE IF EXISTS attendance_record;
DROP TABLE IF EXISTS doctor_profile;
DROP TABLE IF EXISTS p1b_policy;
DROP TABLE IF EXISTS sms_notification;
DROP TABLE IF EXISTS refund_exception;
DROP TABLE IF EXISTS business_log;
DROP TABLE IF EXISTS receipt;
DROP TABLE IF EXISTS charge_item;
DROP TABLE IF EXISTS return_order_item;
DROP TABLE IF EXISTS return_order;
DROP TABLE IF EXISTS stock_flow;
DROP TABLE IF EXISTS dispense_record;
DROP TABLE IF EXISTS prescription_item;
DROP TABLE IF EXISTS prescription;
DROP TABLE IF EXISTS tech_order_item;
DROP TABLE IF EXISTS tech_order;
DROP TABLE IF EXISTS tech_item;
DROP TABLE IF EXISTS drug;
DROP TABLE IF EXISTS medical_record;
DROP TABLE IF EXISTS settlement;
DROP TABLE IF EXISTS registration;
DROP TABLE IF EXISTS schedule;
DROP TABLE IF EXISTS user_preference;
DROP TABLE IF EXISTS patient;
DROP TABLE IF EXISTS patient_account;
DROP TABLE IF EXISTS staff_account;
DROP TABLE IF EXISTS department;
DROP TABLE IF EXISTS real_hospital_department;
DROP TABLE IF EXISTS real_hospital;
DROP TABLE IF EXISTS specialty_category;
DROP TABLE IF EXISTS staff_role;
SET FOREIGN_KEY_CHECKS = 1;

-- ------------------------------------------------------------
-- 账号与权限（胡开鑫：公共底座）
-- ------------------------------------------------------------
CREATE TABLE staff_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    role_code   VARCHAR(40)  NOT NULL,
    name_zh     VARCHAR(60)  NOT NULL,
    name_en     VARCHAR(80)  NOT NULL,
    menu_codes  VARCHAR(500) NOT NULL DEFAULT '',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_role_code (role_code)
) ENGINE = InnoDB COMMENT = '员工角色';

CREATE TABLE specialty_category (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    parent_id     BIGINT       NULL,
    category_code VARCHAR(30)  NOT NULL,
    name_zh       VARCHAR(80)  NOT NULL,
    name_en       VARCHAR(120) NOT NULL,
    level_no      TINYINT      NOT NULL COMMENT '1..4，分类树最多四级',
    sort_no       INT          NOT NULL DEFAULT 0,
    enabled       TINYINT(1)   NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_specialty_category_code (category_code),
    KEY idx_specialty_parent (parent_id),
    CONSTRAINT fk_specialty_parent FOREIGN KEY (parent_id) REFERENCES specialty_category (id),
    CONSTRAINT chk_specialty_level CHECK (level_no BETWEEN 1 AND 4)
) ENGINE = InnoDB COMMENT = '公众挂号科室分类树（教学演示目录，最多四级）';

-- 龙泉驿区真实医院参考（二乙及以上）：仅作就医指引与教学模拟挂号的医院归属，不代表医院官方挂号
CREATE TABLE real_hospital (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    hospital_code     VARCHAR(40)   NOT NULL,
    name_zh           VARCHAR(100)  NOT NULL,
    name_en           VARCHAR(160)  NULL,
    grade_code        VARCHAR(20)   NOT NULL COMMENT 'TERTIARY_A/TERTIARY_B/TERTIARY/SECONDARY_A/SECONDARY_B',
    grade_label_zh    VARCHAR(20)   NOT NULL,
    grade_label_en    VARCHAR(40)   NOT NULL,
    district          VARCHAR(40)   NOT NULL,
    address_zh        VARCHAR(240)  NOT NULL,
    address_en        VARCHAR(300)  NULL,
    phone             VARCHAR(100)  NOT NULL,
    longitude         DECIMAL(10,6) NOT NULL COMMENT '高德 GCJ-02 经度',
    latitude          DECIMAL(10,6) NOT NULL COMMENT '高德 GCJ-02 纬度',
    official_website  VARCHAR(300)  NULL,
    source_url        VARCHAR(400)  NOT NULL,
    source_name       VARCHAR(200)  NOT NULL,
    verified_at       DATE          NOT NULL,
    intro_zh          VARCHAR(1200) NOT NULL,
    intro_en          VARCHAR(1400) NULL,
    display_order     INT           NOT NULL DEFAULT 0,
    enabled           TINYINT(1)    NOT NULL DEFAULT 1,
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_real_hospital_code (hospital_code),
    KEY idx_real_hospital_enabled (enabled, display_order)
) ENGINE = InnoDB COMMENT = '龙泉驿区真实医院参考（二乙及以上；来源官网公开信息）';

CREATE TABLE real_hospital_department (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    hospital_id         BIGINT        NOT NULL,
    name_zh             VARCHAR(120)  NOT NULL,
    name_en             VARCHAR(180)  NULL,
    category_zh         VARCHAR(40)   NOT NULL,
    category_en         VARCHAR(60)   NOT NULL,
    building_zh         VARCHAR(100)  NULL,
    building_en         VARCHAR(140)  NULL,
    floor_zh            VARCHAR(40)   NULL,
    floor_en            VARCHAR(60)   NULL,
    area_zh             VARCHAR(160)  NULL,
    area_en             VARCHAR(200)  NULL,
    location_note_zh    VARCHAR(400)  NULL,
    location_note_en    VARCHAR(500)  NULL,
    location_published  TINYINT(1)    NOT NULL DEFAULT 0,
    source_url          VARCHAR(400)  NULL,
    verified_at         DATE          NOT NULL,
    display_order       INT           NOT NULL DEFAULT 0,
    enabled             TINYINT(1)    NOT NULL DEFAULT 1,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_real_dept_hospital (hospital_id, enabled, display_order),
    CONSTRAINT fk_real_dept_hospital FOREIGN KEY (hospital_id) REFERENCES real_hospital (id)
) ENGINE = InnoDB COMMENT = '真实医院官方公开科室及院内位置（楼栋/楼层/区域，诊室以现场为准）';

CREATE TABLE department (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    dept_code   VARCHAR(30)  NOT NULL,
    dept_type   VARCHAR(20)  NOT NULL COMMENT 'CLINICAL/CHECK/LAB/TREATMENT/PHARMACY',
    specialty_id BIGINT      NULL COMMENT '旧教学分类树叶子映射（历史兼容，可为空）',
    real_hospital_id   BIGINT NULL COMMENT '真实医院参考ID（教学模拟挂号归属）',
    real_department_id BIGINT NULL COMMENT '真实医院公开科室ID',
    name_zh     VARCHAR(60)  NOT NULL,
    name_en     VARCHAR(100) NOT NULL,
    enabled     TINYINT(1)   NOT NULL DEFAULT 1,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_department_code (dept_code),
    UNIQUE KEY uk_department_real_department (real_department_id),
    KEY idx_department_specialty (specialty_id),
    KEY idx_department_real_hospital (real_hospital_id, enabled),
    CONSTRAINT fk_department_specialty FOREIGN KEY (specialty_id) REFERENCES specialty_category (id),
    CONSTRAINT fk_department_real_hospital FOREIGN KEY (real_hospital_id) REFERENCES real_hospital (id),
    CONSTRAINT fk_department_real_department FOREIGN KEY (real_department_id) REFERENCES real_hospital_department (id)
) ENGINE = InnoDB COMMENT = '科室主数据（教学模拟挂号科室；real_hospital_id 关联龙泉驿区真实医院参考）';

CREATE TABLE staff_account (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    staff_no      VARCHAR(30)  NOT NULL,
    login_name    VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(200) NOT NULL,
    name_zh       VARCHAR(60)  NOT NULL,
    name_en       VARCHAR(80)  NOT NULL,
    role_id       BIGINT       NOT NULL,
    department_id BIGINT       NULL,
    enabled       TINYINT(1)   NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_no (staff_no),
    UNIQUE KEY uk_staff_login (login_name),
    KEY idx_staff_role (role_id),
    KEY idx_staff_department (department_id),
    CONSTRAINT fk_staff_role FOREIGN KEY (role_id) REFERENCES staff_role (id),
    CONSTRAINT fk_staff_department FOREIGN KEY (department_id) REFERENCES department (id)
) ENGINE = InnoDB COMMENT = '员工账号';

CREATE TABLE patient_account (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    login_name    VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(200) NOT NULL,
    name          VARCHAR(60)  NOT NULL,
    phone         VARCHAR(20)  NULL,
    email         VARCHAR(100) NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
    last_login_at DATETIME     NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_patient_account_login (login_name)
) ENGINE = InnoDB COMMENT = '公众账号';

CREATE TABLE patient (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    patient_no         VARCHAR(30) NOT NULL,
    patient_account_id BIGINT      NULL COMMENT '窗口建档患者可为空',
    name               VARCHAR(60) NOT NULL,
    document_type      VARCHAR(20) NOT NULL COMMENT 'ID_CARD/PASSPORT/OTHER',
    document_no        VARCHAR(40) NOT NULL,
    phone              VARCHAR(20) NULL,
    gender             VARCHAR(10) NULL COMMENT 'MALE/FEMALE/OTHER',
    birth_date         DATE        NULL,
    created_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_patient_no (patient_no),
    UNIQUE KEY uk_patient_document (document_type, document_no),
    KEY idx_patient_account (patient_account_id),
    KEY idx_patient_name (name),
    CONSTRAINT fk_patient_account FOREIGN KEY (patient_account_id) REFERENCES patient_account (id)
) ENGINE = InnoDB COMMENT = '患者/实际就诊人档案';

CREATE TABLE user_preference (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    patient_account_id BIGINT      NOT NULL,
    language           VARCHAR(10) NOT NULL DEFAULT 'zh-CN',
    theme              VARCHAR(10) NOT NULL DEFAULT 'light',
    font_size          VARCHAR(20) NOT NULL DEFAULT 'standard' COMMENT 'standard/large/extra_large',
    elderly_mode       TINYINT(1)  NOT NULL DEFAULT 0,
    created_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_preference_account (patient_account_id),
    CONSTRAINT fk_preference_account FOREIGN KEY (patient_account_id) REFERENCES patient_account (id)
) ENGINE = InnoDB COMMENT = '公众账号展示偏好';

-- ------------------------------------------------------------
-- 号源与挂号（胡开鑫：患者与号源）
-- ------------------------------------------------------------
CREATE TABLE schedule (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    doctor_id        BIGINT        NOT NULL,
    department_id    BIGINT        NOT NULL,
    work_date        DATE          NOT NULL,
    period           VARCHAR(10)   NOT NULL COMMENT 'AM/PM',
    total_slots      INT           NOT NULL,
    remaining_slots  INT           NOT NULL,
    registration_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    enabled          TINYINT(1)    NOT NULL DEFAULT 1,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_schedule_query (work_date, department_id, enabled),
    KEY idx_schedule_doctor (doctor_id),
    UNIQUE KEY uk_schedule_doctor_slot (doctor_id, work_date, period),
    CONSTRAINT fk_schedule_doctor FOREIGN KEY (doctor_id) REFERENCES staff_account (id),
    CONSTRAINT fk_schedule_department FOREIGN KEY (department_id) REFERENCES department (id),
    CONSTRAINT chk_schedule_slots CHECK (remaining_slots >= 0 AND remaining_slots <= total_slots)
) ENGINE = InnoDB COMMENT = '医生排班与号源池';

CREATE TABLE registration (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    registration_no  VARCHAR(40)   NOT NULL,
    patient_id       BIGINT        NOT NULL,
    schedule_id      BIGINT        NOT NULL,
    department_id    BIGINT        NOT NULL,
    doctor_id        BIGINT        NOT NULL,
    channel          VARCHAR(30)   NOT NULL COMMENT 'WINDOW/PUBLIC_SELF_SERVICE',
    queue_no         VARCHAR(16)   NOT NULL,
    status           VARCHAR(30)   NOT NULL COMMENT 'RESERVED/WAIT_PAY/WAIT_CONSULTATION/IN_CONSULTATION/COMPLETED/CANCELLED',
    registration_fee DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    language         VARCHAR(10)   NOT NULL DEFAULT 'zh-CN',
    paid_at          DATETIME      NULL,
    cancelled_at     DATETIME      NULL,
    queue_voided     TINYINT(1)    NOT NULL DEFAULT 0,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_registration_no (registration_no),
    UNIQUE KEY uk_registration_schedule_queue (schedule_id, queue_no),
    KEY idx_registration_patient (patient_id),
    KEY idx_registration_status (status),
    KEY idx_registration_schedule (schedule_id),
    CONSTRAINT fk_registration_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
    CONSTRAINT fk_registration_schedule FOREIGN KEY (schedule_id) REFERENCES schedule (id),
    CONSTRAINT fk_registration_department FOREIGN KEY (department_id) REFERENCES department (id),
    CONSTRAINT fk_registration_doctor FOREIGN KEY (doctor_id) REFERENCES staff_account (id)
) ENGINE = InnoDB COMMENT = '挂号单/就诊主单';

-- ------------------------------------------------------------
-- 收费、凭据（胡开鑫：收费、退费与凭据）
-- ------------------------------------------------------------
CREATE TABLE settlement (
    id                          BIGINT        NOT NULL AUTO_INCREMENT,
    settlement_no               VARCHAR(40)   NOT NULL,
    registration_id             BIGINT        NOT NULL,
    source_type                 VARCHAR(30)   NOT NULL COMMENT 'REGISTRATION_FEE/TECH_ORDER/PRESCRIPTION',
    source_id                   BIGINT        NOT NULL,
    receivable_amount           DECIMAL(10,2) NOT NULL,
    paid_amount                 DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    refunded_amount             DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    status                      VARCHAR(20)   NOT NULL DEFAULT 'WAIT_PAY' COMMENT 'WAIT_PAY/PAID/REFUNDED/CANCELLED（未缴费来源作废后取消）',
    selected_payment_method     VARCHAR(40)   NULL COMMENT '医生/收费员询问后选定方式（改选后仍保留原选定）',
    selected_by                 BIGINT        NULL,
    selected_at                 DATETIME      NULL,
    payment_method              VARCHAR(40)   NULL COMMENT '实际支付方式',
    payment_method_changed_reason VARCHAR(255) NULL,
    paid_by                     BIGINT        NULL,
    paid_at                     DATETIME      NULL,
    refund_reason               VARCHAR(255)  NULL,
    refunded_by                 BIGINT        NULL,
    refunded_at                 DATETIME      NULL,
    simulated_arrival_at        DATETIME      NULL COMMENT 'P1-A模拟退款到账时间（仅演示，不是真实资金）',
    cancel_reason               VARCHAR(255)  NULL COMMENT '未缴费来源单据作废/取消导致收费单取消的原因',
    cancelled_by                BIGINT        NULL,
    cancelled_at                DATETIME      NULL,
    created_at                  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_settlement_no (settlement_no),
    UNIQUE KEY uk_settlement_source (source_type, source_id),
    KEY idx_settlement_registration (registration_id),
    KEY idx_settlement_status (status),
    CONSTRAINT fk_settlement_registration FOREIGN KEY (registration_id) REFERENCES registration (id)
) ENGINE = InnoDB COMMENT = '收费单（每张来源单据最多一张）';

CREATE TABLE charge_item (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    settlement_id       BIGINT        NOT NULL,
    category            VARCHAR(30)   NOT NULL COMMENT 'REGISTRATION_FEE/TECH_ORDER/PRESCRIPTION',
    item_name_snapshot  VARCHAR(120)  NOT NULL,
    unit_price_snapshot DECIMAL(10,2) NOT NULL,
    quantity            INT           NOT NULL DEFAULT 1,
    amount              DECIMAL(10,2) NOT NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_charge_item_settlement (settlement_id),
    CONSTRAINT fk_charge_item_settlement FOREIGN KEY (settlement_id) REFERENCES settlement (id)
) ENGINE = InnoDB COMMENT = '收费明细（价格快照）';

CREATE TABLE receipt (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    receipt_no      VARCHAR(40)  NOT NULL,
    settlement_id   BIGINT       NOT NULL,
    receipt_type    VARCHAR(20)  NOT NULL COMMENT 'PAPER/ELECTRONIC',
    recipient_email VARCHAR(100) NULL,
    send_status     VARCHAR(20)  NOT NULL DEFAULT 'GENERATED' COMMENT 'GENERATED/SIMULATED_SENT',
    sent_at         DATETIME     NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_receipt_no (receipt_no),
    KEY idx_receipt_settlement (settlement_id),
    CONSTRAINT fk_receipt_settlement FOREIGN KEY (settlement_id) REFERENCES settlement (id)
) ENGINE = InnoDB COMMENT = '收费凭据（纸质默认；电子版模拟发送）';

-- ------------------------------------------------------------
-- P1-A 加分项：模拟短信、退款异常复核（全部为教学模拟，不接真实网关/资金）
-- ------------------------------------------------------------
CREATE TABLE sms_notification (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    notification_no       VARCHAR(40)  NOT NULL,
    patient_account_id    BIGINT       NULL,
    patient_id            BIGINT       NULL,
    registration_id       BIGINT       NULL,
    recipient_phone_mask  VARCHAR(40)  NOT NULL,
    template_code         VARCHAR(50)  NOT NULL COMMENT 'REGISTRATION_SUCCESS/CANCEL_WINDOW/REGISTRATION_CANCELLED/REFUND_ACCEPTED/REFUND_ARRIVED',
    language              VARCHAR(10)  NOT NULL DEFAULT 'zh-CN',
    content               VARCHAR(600) NOT NULL,
    status                VARCHAR(24)  NOT NULL COMMENT 'SIMULATED_SENT/SKIPPED_NO_PHONE',
    provider              VARCHAR(30)  NOT NULL DEFAULT 'DEMO_SMS_GATEWAY',
    simulated_sent_at     DATETIME     NOT NULL,
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_sms_notification_no (notification_no),
    KEY idx_sms_patient_account (patient_account_id, simulated_sent_at),
    KEY idx_sms_registration (registration_id, simulated_sent_at)
) ENGINE = InnoDB COMMENT = '模拟短信发送记录（不接真实短信网关，仅保存脱敏手机号）';

CREATE TABLE refund_exception (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    exception_no          VARCHAR(40)  NOT NULL,
    settlement_id         BIGINT       NOT NULL,
    reported_by_account   BIGINT       NOT NULL,
    reason                VARCHAR(255) NOT NULL,
    status                VARCHAR(20)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/RESOLVED',
    open_settlement_id    BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'OPEN' THEN settlement_id ELSE NULL END) STORED COMMENT '仅OPEN行取settlement_id，配合唯一约束保证同一收费单最多1条OPEN异常',
    review_result         VARCHAR(30)  NULL COMMENT 'SIMULATED_ARRIVED_CONFIRMED/KEEP_PROCESSING',
    review_note           VARCHAR(255) NULL,
    reviewed_by           BIGINT       NULL,
    reviewed_at           DATETIME     NULL,
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_exception_no (exception_no),
    UNIQUE KEY uk_refund_exception_open (open_settlement_id),
    KEY idx_refund_exception_settlement (settlement_id, status),
    CONSTRAINT fk_refund_exception_settlement FOREIGN KEY (settlement_id) REFERENCES settlement (id),
    CONSTRAINT fk_refund_exception_account FOREIGN KEY (reported_by_account) REFERENCES patient_account (id),
    CONSTRAINT fk_refund_exception_reviewer FOREIGN KEY (reviewed_by) REFERENCES staff_account (id)
) ENGINE = InnoDB COMMENT = '退费异常人工复核队列（模拟，不接真实银行或支付机构）';

-- ------------------------------------------------------------
-- 以下为全组共享表结构（其他成员按本基线实现各自领域）
-- ------------------------------------------------------------
CREATE TABLE medical_record (
    id                     BIGINT       NOT NULL AUTO_INCREMENT,
    registration_id        BIGINT       NOT NULL,
    doctor_id              BIGINT       NOT NULL,
    chief_complaint        TEXT         NULL,
    present_illness        TEXT         NULL,
    past_history           TEXT         NULL,
    preliminary_diagnosis  VARCHAR(500) NULL,
    final_diagnosis        VARCHAR(500) NULL,
    doctor_advice          TEXT         NULL,
    archived_at            DATETIME     NULL COMMENT '病历归档时间；NULL 表示未归档，由门诊医生域在归档时写入',
    created_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_medical_record_registration (registration_id),
    CONSTRAINT fk_medical_record_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT fk_medical_record_doctor FOREIGN KEY (doctor_id) REFERENCES staff_account (id)
) ENGINE = InnoDB COMMENT = '门诊病历（与挂号单一对一）';

CREATE TABLE tech_item (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    item_code     VARCHAR(30)   NOT NULL,
    tech_type     VARCHAR(20)   NOT NULL COMMENT 'CHECK/LAB/TREATMENT',
    department_id BIGINT        NOT NULL,
    name_zh       VARCHAR(100)  NOT NULL,
    name_en       VARCHAR(150)  NOT NULL,
    unit_price    DECIMAL(10,2) NOT NULL,
    enabled       TINYINT(1)    NOT NULL DEFAULT 1,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tech_item_code (item_code),
    CONSTRAINT fk_tech_item_department FOREIGN KEY (department_id) REFERENCES department (id)
) ENGINE = InnoDB COMMENT = '医技项目目录';

CREATE TABLE tech_order (
    id                         BIGINT        NOT NULL AUTO_INCREMENT,
    order_no                   VARCHAR(40)   NOT NULL,
    registration_id            BIGINT        NOT NULL,
    prescribing_doctor_id      BIGINT        NOT NULL,
    executing_department_id    BIGINT        NOT NULL,
    tech_type                  VARCHAR(20)   NOT NULL COMMENT 'CHECK/LAB/TREATMENT',
    status                     VARCHAR(20)   NOT NULL DEFAULT 'WAIT_PAY' COMMENT 'WAIT_PAY/WAIT_EXECUTE/COMPLETED/VOIDED/REFUNDED',
    total_amount               DECIMAL(10,2) NOT NULL,
    selected_payment_method    VARCHAR(40)   NULL,
    selected_by                BIGINT        NULL,
    selected_at                DATETIME      NULL,
    result_content_draft       TEXT          NULL,
    draft_saved_at             DATETIME      NULL COMMENT '草稿最近保存时间',
    draft_saved_by             BIGINT        NULL COMMENT '草稿最近保存人',
    result_content             TEXT          NULL,
    result_doctor_id           BIGINT        NULL,
    started_at                 DATETIME      NULL COMMENT '实际开始执行事实（BR-07 退费判断依据）',
    started_by                 BIGINT        NULL,
    completed_at               DATETIME      NULL,
    voided_at                  DATETIME      NULL COMMENT '医生作废未缴费申请时间',
    voided_by                  BIGINT        NULL,
    refunded_at                DATETIME      NULL COMMENT '退费关闭时间',
    refunded_by                BIGINT        NULL,
    refund_reason              VARCHAR(255)  NULL COMMENT '退费关闭原因',
    created_at                 DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                 DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tech_order_no (order_no),
    KEY idx_tech_order_registration (registration_id),
    KEY idx_tech_order_exec (executing_department_id, tech_type, status),
    CONSTRAINT fk_tech_order_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT fk_tech_order_doctor FOREIGN KEY (prescribing_doctor_id) REFERENCES staff_account (id),
    CONSTRAINT fk_tech_order_department FOREIGN KEY (executing_department_id) REFERENCES department (id)
) ENGINE = InnoDB COMMENT = '医技申请（三类共用主单）';

CREATE TABLE tech_order_item (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    tech_order_id       BIGINT        NOT NULL,
    tech_item_id        BIGINT        NOT NULL,
    item_name_snapshot  VARCHAR(120)  NOT NULL,
    unit_price_snapshot DECIMAL(10,2) NOT NULL,
    quantity            INT           NOT NULL DEFAULT 1,
    amount              DECIMAL(10,2) NOT NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_tech_order_item_order (tech_order_id),
    CONSTRAINT fk_tech_order_item_order FOREIGN KEY (tech_order_id) REFERENCES tech_order (id),
    CONSTRAINT fk_tech_order_item_item FOREIGN KEY (tech_item_id) REFERENCES tech_item (id)
) ENGINE = InnoDB COMMENT = '医技申请明细';

CREATE TABLE drug (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    drug_code      VARCHAR(30)   NOT NULL,
    name_zh        VARCHAR(100)  NOT NULL,
    name_en        VARCHAR(150)  NOT NULL,
    spec           VARCHAR(80)   NOT NULL,
    unit           VARCHAR(20)   NOT NULL,
    unit_price     DECIMAL(10,2) NOT NULL,
    stock_quantity INT           NOT NULL DEFAULT 0,
    enabled        TINYINT(1)    NOT NULL DEFAULT 1,
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_drug_code (drug_code),
    CONSTRAINT chk_drug_stock CHECK (stock_quantity >= 0),
    CONSTRAINT chk_drug_price CHECK (unit_price >= 0)
) ENGINE = InnoDB COMMENT = '药品目录与当前库存';

CREATE TABLE prescription (
    id                      BIGINT        NOT NULL AUTO_INCREMENT,
    prescription_no         VARCHAR(40)   NOT NULL,
    registration_id         BIGINT        NOT NULL,
    doctor_id               BIGINT        NOT NULL,
    status                  VARCHAR(20)   NOT NULL DEFAULT 'WAIT_PAY' COMMENT 'WAIT_PAY/WAIT_DISPENSE/DISPENSED/VOIDED/REFUNDED/RETURNED',
    total_amount            DECIMAL(10,2) NOT NULL,
    selected_payment_method VARCHAR(40)   NULL,
    selected_by             BIGINT        NULL,
    selected_at             DATETIME      NULL,
    dispensed_at            DATETIME      NULL,
    created_at              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_prescription_no (prescription_no),
    KEY idx_prescription_registration (registration_id),
    CONSTRAINT fk_prescription_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT fk_prescription_doctor FOREIGN KEY (doctor_id) REFERENCES staff_account (id)
) ENGINE = InnoDB COMMENT = '处方主单';

CREATE TABLE prescription_item (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    prescription_id     BIGINT        NOT NULL,
    drug_id             BIGINT        NOT NULL,
    drug_name_snapshot  VARCHAR(120)  NOT NULL,
    spec_snapshot       VARCHAR(80)   NOT NULL,
    unit_price_snapshot DECIMAL(10,2) NOT NULL,
    quantity            INT           NOT NULL,
    usage_method        VARCHAR(100)  NULL,
    dosage              VARCHAR(100)  NULL,
    frequency           VARCHAR(100)  NULL,
    days                INT           NULL,
    amount              DECIMAL(10,2) NOT NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_prescription_item_prescription (prescription_id),
    CONSTRAINT fk_prescription_item_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id),
    CONSTRAINT fk_prescription_item_drug FOREIGN KEY (drug_id) REFERENCES drug (id),
    CONSTRAINT chk_prescription_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_prescription_item_amount CHECK (amount >= 0)
) ENGINE = InnoDB COMMENT = '处方明细';

CREATE TABLE dispense_record (
    id              BIGINT   NOT NULL AUTO_INCREMENT,
    dispense_no     VARCHAR(40) NOT NULL,
    prescription_id BIGINT   NOT NULL,
    pharmacist_id   BIGINT   NOT NULL,
    dispensed_at    DATETIME NOT NULL,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dispense_no (dispense_no),
    UNIQUE KEY uk_dispense_prescription (prescription_id),
    CONSTRAINT fk_dispense_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id),
    CONSTRAINT fk_dispense_pharmacist FOREIGN KEY (pharmacist_id) REFERENCES staff_account (id)
) ENGINE = InnoDB COMMENT = '发药记录';

CREATE TABLE return_order (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    return_no          VARCHAR(40)  NOT NULL,
    dispense_record_id BIGINT       NOT NULL,
    prescription_id    BIGINT       NOT NULL,
    settlement_id      BIGINT       NOT NULL,
    pharmacist_id      BIGINT       NOT NULL,
    status             VARCHAR(20)  NOT NULL DEFAULT 'WAIT_REFUND' COMMENT 'WAIT_REFUND/COMPLETED',
    reason             VARCHAR(255) NULL,
    accepted_at        DATETIME     NULL,
    refunded_at        DATETIME     NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_return_no (return_no),
    UNIQUE KEY uk_return_prescription (prescription_id),
    CONSTRAINT fk_return_dispense FOREIGN KEY (dispense_record_id) REFERENCES dispense_record (id),
    CONSTRAINT fk_return_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id),
    CONSTRAINT fk_return_settlement FOREIGN KEY (settlement_id) REFERENCES settlement (id),
    CONSTRAINT fk_return_pharmacist FOREIGN KEY (pharmacist_id) REFERENCES staff_account (id)
) ENGINE = InnoDB COMMENT = '退药单（V1 整张处方退药）';

CREATE TABLE return_order_item (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    return_order_id    BIGINT       NOT NULL,
    drug_id            BIGINT       NOT NULL,
    drug_name_snapshot VARCHAR(120) NOT NULL,
    quantity           INT          NOT NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_return_item_order (return_order_id),
    CONSTRAINT fk_return_item_order FOREIGN KEY (return_order_id) REFERENCES return_order (id),
    CONSTRAINT fk_return_item_drug FOREIGN KEY (drug_id) REFERENCES drug (id),
    CONSTRAINT chk_return_item_quantity CHECK (quantity > 0)
) ENGINE = InnoDB COMMENT = '退药明细';

CREATE TABLE stock_flow (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    drug_id         BIGINT       NOT NULL,
    flow_type       VARCHAR(30)  NOT NULL COMMENT 'INBOUND/DISPENSE_OUT/RETURN_IN/ADJUST_INCREASE/ADJUST_DECREASE',
    quantity_change INT          NOT NULL,
    before_quantity INT          NOT NULL,
    after_quantity  INT          NOT NULL,
    business_type   VARCHAR(30)  NOT NULL,
    business_id     BIGINT       NOT NULL,
    operator_id     BIGINT       NOT NULL,
    occurred_at     DATETIME     NOT NULL,
    remark          VARCHAR(255) NULL COMMENT '操作原因/业务说明（入库来源、调整原因、发药处方号、退药单号等）',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_stock_flow_drug (drug_id),
    KEY idx_stock_flow_occurred (occurred_at),
    CONSTRAINT fk_stock_flow_drug FOREIGN KEY (drug_id) REFERENCES drug (id),
    CONSTRAINT chk_stock_flow_type CHECK (flow_type IN ('INBOUND', 'DISPENSE_OUT', 'RETURN_IN', 'ADJUST_INCREASE', 'ADJUST_DECREASE')),
    CONSTRAINT chk_stock_flow_change CHECK (quantity_change <> 0),
    CONSTRAINT chk_stock_flow_balance CHECK (before_quantity >= 0 AND after_quantity >= 0 AND after_quantity = before_quantity + quantity_change)
) ENGINE = InnoDB COMMENT = '库存流水（只追加）';

CREATE TABLE business_log (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    business_type VARCHAR(30)   NOT NULL,
    business_id   BIGINT        NULL,
    action        VARCHAR(60)   NOT NULL,
    from_status   VARCHAR(30)   NULL,
    to_status     VARCHAR(30)   NULL,
    operator_type VARCHAR(20)   NOT NULL COMMENT 'STAFF/PATIENT/SYSTEM',
    operator_id   BIGINT        NULL,
    operator_name VARCHAR(80)   NULL,
    patient_id    BIGINT        NULL,
    registration_id BIGINT      NULL,
    amount        DECIMAL(10,2) NULL,
    reason        VARCHAR(255)  NULL,
    remark        VARCHAR(500)  NULL,
    occurred_at   DATETIME      NOT NULL,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_business_log_object (business_type, business_id),
    KEY idx_business_log_registration (registration_id),
    KEY idx_business_log_time (occurred_at)
) ENGINE = InnoDB COMMENT = '业务操作审计日志（只追加）';

-- ------------------------------------------------------------
-- P1-B 教学候选：取号签到 / 同日冲突 / 爽约信誉 / 替诊 / 规则配置
-- 以下参数是可配置的教学演示默认值，不是已获业务负责人确认的正式规则。
-- ------------------------------------------------------------
CREATE TABLE p1b_policy (
    id                  TINYINT      NOT NULL,
    initial_score       INT          NOT NULL,
    no_show_deduction   INT          NOT NULL,
    restrict_threshold  INT          NOT NULL,
    restriction_days    INT          NOT NULL,
    recovery_bonus      INT          NOT NULL,
    duplicate_scope     VARCHAR(20)  NOT NULL DEFAULT 'SAME_DAY',
    duplicate_mode      VARCHAR(20)  NOT NULL DEFAULT 'WARN_CONFIRM',
    note                VARCHAR(300) NOT NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_p1b_policy_single CHECK (id = 1),
    CONSTRAINT chk_p1b_policy_values CHECK (initial_score BETWEEN 1 AND 100 AND no_show_deduction > 0
        AND restrict_threshold BETWEEN 0 AND 100 AND restriction_days > 0 AND recovery_bonus > 0)
) ENGINE = InnoDB COMMENT = 'P1-B教学默认规则（可配置，待业务正式确认）';

CREATE TABLE doctor_profile (
    staff_id   BIGINT      NOT NULL,
    level_code VARCHAR(30) NOT NULL COMMENT 'ATTENDING/ASSOCIATE_CHIEF/CHIEF',
    level_rank TINYINT     NOT NULL COMMENT '2住院/主治教学基础；3副主任；4主任。数值越大等级越高',
    PRIMARY KEY (staff_id),
    CONSTRAINT fk_doctor_profile_staff FOREIGN KEY (staff_id) REFERENCES staff_account (id),
    CONSTRAINT chk_doctor_level CHECK (level_code IN ('ATTENDING', 'ASSOCIATE_CHIEF', 'CHIEF') AND level_rank IN (2, 3, 4))
) ENGINE = InnoDB COMMENT = 'P1-B教学医生等级（替诊更高等级校验用）';

CREATE TABLE attendance_record (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    registration_id BIGINT    NOT NULL,
    action_type   VARCHAR(20) NOT NULL COMMENT 'PICKUP取号 / CHECKIN签到',
    channel       VARCHAR(30) NOT NULL COMMENT 'WINDOW/PUBLIC_SELF_SERVICE',
    operator_type VARCHAR(20) NOT NULL COMMENT 'STAFF/PATIENT',
    operator_id   BIGINT      NULL,
    occurred_at   DATETIME    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_attendance_reg_action (registration_id, action_type),
    CONSTRAINT fk_attendance_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT chk_attendance_action CHECK (action_type IN ('PICKUP', 'CHECKIN'))
) ENGINE = InnoDB COMMENT = 'P1-B取号/签到事实记录（两项独立）';

CREATE TABLE patient_credit (
    patient_id       BIGINT      NOT NULL,
    score            INT         NOT NULL,
    restricted_until DATETIME    NULL,
    updated_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (patient_id),
    CONSTRAINT fk_credit_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
    CONSTRAINT chk_credit_score CHECK (score BETWEEN 0 AND 100)
) ENGINE = InnoDB COMMENT = 'P1-B实际就诊人信誉分（教学演示）';

CREATE TABLE credit_ledger (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    patient_id      BIGINT      NOT NULL,
    registration_id BIGINT      NULL,
    event_type      VARCHAR(30) NOT NULL COMMENT 'NO_SHOW_DEDUCTION/VISIT_RECOVERY',
    delta           INT         NOT NULL COMMENT '带符号分值变化',
    score_after     INT         NOT NULL,
    note            VARCHAR(300) NULL,
    occurred_at     DATETIME    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_credit_event_registration (registration_id, event_type),
    KEY idx_credit_patient (patient_id, occurred_at),
    CONSTRAINT fk_credit_ledger_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
    CONSTRAINT fk_credit_ledger_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT chk_credit_delta CHECK (delta <> 0),
    CONSTRAINT chk_credit_event CHECK (event_type IN ('NO_SHOW_DEDUCTION', 'VISIT_RECOVERY'))
) ENGINE = InnoDB COMMENT = 'P1-B信誉分变动流水（只追加）';

CREATE TABLE no_show_record (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    registration_id BIGINT      NOT NULL,
    patient_id      BIGINT      NOT NULL,
    deducted        INT         NOT NULL,
    score_after     INT         NOT NULL,
    settled_at      DATETIME    NOT NULL,
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_no_show_registration (registration_id),
    KEY idx_no_show_patient (patient_id, settled_at),
    CONSTRAINT fk_no_show_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT fk_no_show_patient FOREIGN KEY (patient_id) REFERENCES patient (id)
) ENGINE = InnoDB COMMENT = 'P1-B爽约事实（每挂号单最多一次）';

CREATE TABLE replacement_offer (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    offer_no              VARCHAR(40)  NOT NULL,
    registration_id       BIGINT       NOT NULL,
    patient_id            BIGINT       NOT NULL,
    original_schedule_id  BIGINT       NOT NULL,
    original_doctor_id    BIGINT       NOT NULL,
    original_doctor_level VARCHAR(30)  NOT NULL,
    original_doctor_rank  TINYINT      NOT NULL,
    proposed_schedule_id  BIGINT       NOT NULL,
    proposed_doctor_id    BIGINT       NOT NULL,
    proposed_doctor_level VARCHAR(30)  NOT NULL,
    proposed_doctor_rank  TINYINT      NOT NULL,
    original_fee          DECIMAL(10,2) NOT NULL,
    reason                VARCHAR(300) NOT NULL COMMENT '非患者原因说明',
    status                VARCHAR(30)  NOT NULL DEFAULT 'PENDING_PATIENT' COMMENT 'PENDING_PATIENT/ACCEPTED/REJECTED/MANUAL_CLOSED/INVALIDATED；INVALIDATED=退号/完成/过期后接受失败，不占号',
    follow_up_status      VARCHAR(20)  NOT NULL DEFAULT 'NONE' COMMENT 'NONE/OPEN/CLOSED；仅拒绝后人工跟进',
    follow_up_note        VARCHAR(500) NULL,
    created_by            BIGINT       NOT NULL,
    created_at            DATETIME     NOT NULL,
    responded_at          DATETIME     NULL,
    follow_up_at          DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_replacement_offer_no (offer_no),
    UNIQUE KEY uk_replacement_registration (registration_id),
    KEY idx_replacement_patient (patient_id, created_at),
    CONSTRAINT fk_replacement_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT fk_replacement_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
    CONSTRAINT fk_replacement_original_schedule FOREIGN KEY (original_schedule_id) REFERENCES schedule (id),
    CONSTRAINT fk_replacement_proposed_schedule FOREIGN KEY (proposed_schedule_id) REFERENCES schedule (id),
    CONSTRAINT fk_replacement_original_doctor FOREIGN KEY (original_doctor_id) REFERENCES staff_account (id),
    CONSTRAINT fk_replacement_proposed_doctor FOREIGN KEY (proposed_doctor_id) REFERENCES staff_account (id),
    CONSTRAINT chk_replacement_higher_level CHECK (proposed_doctor_rank > original_doctor_rank),
    CONSTRAINT chk_replacement_status CHECK (status IN ('PENDING_PATIENT', 'ACCEPTED', 'REJECTED', 'MANUAL_CLOSED', 'INVALIDATED'))
) ENGINE = InnoDB COMMENT = 'P1-B非患者原因替诊告知与选择';

-- ------------------------------------------------------------
-- 增量数据库迁移记录（update-db.bat / scripts/update-db.ps1）
-- ------------------------------------------------------------
CREATE TABLE schema_migration (
    version       VARCHAR(80)  NOT NULL,
    description   VARCHAR(200) NULL,
    checksum      CHAR(64)     NULL,
    applied_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (version)
) ENGINE = InnoDB COMMENT = '增量数据库迁移版本记录';

-- ------------------------------------------------------------
-- P2 FR-23 优待政策教学模拟（迁移008；008避让A1报告007）
-- 自述条件、提交模拟申请即自动通过；没有工作人员审核，不接真实证件核验。
-- ------------------------------------------------------------
CREATE TABLE patient_priority_application (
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

CREATE TABLE patient_priority_event (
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

-- ------------------------------------------------------------
-- A2药师审方/用药指导 + B1患者版小结（迁移009）
-- ------------------------------------------------------------
CREATE TABLE prescription_review (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    prescription_id    BIGINT       NOT NULL,
    version_no         INT          NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    rule_version       VARCHAR(80)  NULL,
    rule_hits_json     TEXT         NULL,
    submitted_by       BIGINT       NOT NULL,
    submitted_at       DATETIME     NOT NULL,
    reviewer_id        BIGINT       NULL,
    reviewed_at        DATETIME     NULL,
    review_comment     VARCHAR(500) NULL,
    doctor_response    VARCHAR(500) NULL,
    pending_key        BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN prescription_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_prescription_review_version (prescription_id, version_no),
    UNIQUE KEY uk_prescription_review_pending (pending_key),
    KEY idx_prescription_review_status (status, submitted_at),
    CONSTRAINT fk_rx_review_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id),
    CONSTRAINT fk_rx_review_submitter FOREIGN KEY (submitted_by) REFERENCES staff_account (id),
    CONSTRAINT fk_rx_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES staff_account (id),
    CONSTRAINT chk_rx_review_status CHECK (status IN ('PENDING','APPROVED','RETURNED','CANCELLED')),
    CONSTRAINT chk_rx_review_version CHECK (version_no > 0)
) ENGINE = InnoDB COMMENT = 'A2药师审方版本：待审/通过/退回/作废关闭，未通过禁止收费发药';

CREATE TABLE prescription_guidance (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    prescription_id   BIGINT       NOT NULL,
    review_id         BIGINT       NOT NULL,
    template_version  VARCHAR(80)  NOT NULL,
    guidance_json     TEXT         NOT NULL,
    published_at      DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_guidance_prescription (prescription_id),
    UNIQUE KEY uk_guidance_review (review_id),
    CONSTRAINT fk_guidance_prescription FOREIGN KEY (prescription_id) REFERENCES prescription (id),
    CONSTRAINT fk_guidance_review FOREIGN KEY (review_id) REFERENCES prescription_review (id)
) ENGINE = InnoDB COMMENT = 'A2药师审方通过时冻结的教学用药指导快照';

CREATE TABLE patient_visit_summary (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    registration_id  BIGINT       NOT NULL,
    version_no       INT          NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    title            VARCHAR(200) NOT NULL,
    summary_text     TEXT         NOT NULL,
    advice_text      TEXT         NOT NULL,
    followup_note    VARCHAR(500) NULL,
    created_by       BIGINT       NOT NULL,
    created_at       DATETIME     NOT NULL,
    updated_at       DATETIME     NOT NULL,
    published_by     BIGINT       NULL,
    published_at     DATETIME     NULL,
    draft_key        BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'DRAFT' THEN registration_id ELSE NULL END) STORED,
    published_key    BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'PUBLISHED' THEN registration_id ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_summary_registration_version (registration_id, version_no),
    UNIQUE KEY uk_summary_draft_registration (draft_key),
    UNIQUE KEY uk_summary_published_registration (published_key),
    KEY idx_summary_registration_status (registration_id, status),
    CONSTRAINT fk_summary_registration FOREIGN KEY (registration_id) REFERENCES registration (id),
    CONSTRAINT fk_summary_creator FOREIGN KEY (created_by) REFERENCES staff_account (id),
    CONSTRAINT fk_summary_publisher FOREIGN KEY (published_by) REFERENCES staff_account (id),
    CONSTRAINT chk_summary_status CHECK (status IN ('DRAFT','PUBLISHED','SUPERSEDED')),
    CONSTRAINT chk_summary_version CHECK (version_no > 0)
) ENGINE = InnoDB COMMENT = 'B1医生发布的患者版小结：草稿/已发布/被新版替代，冻结版本不可覆盖';

-- ------------------------------------------------------------
-- A1报告版本、审核发布、异常回传（迁移007）
-- ------------------------------------------------------------
CREATE TABLE tech_report_version (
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

CREATE TABLE tech_report_event (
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

CREATE TABLE tech_report_alert (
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
