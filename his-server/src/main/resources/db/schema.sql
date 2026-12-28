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

CREATE TABLE department (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    dept_code   VARCHAR(30)  NOT NULL,
    dept_type   VARCHAR(20)  NOT NULL COMMENT 'CLINICAL/CHECK/LAB/TREATMENT/PHARMACY',
    name_zh     VARCHAR(60)  NOT NULL,
    name_en     VARCHAR(100) NOT NULL,
    enabled     TINYINT(1)   NOT NULL DEFAULT 1,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_department_code (dept_code)
) ENGINE = InnoDB COMMENT = '科室主数据';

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
