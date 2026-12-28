-- =====================================================================
-- 东软云医院挂号系统 · 药房药库域（张鹏飞）建库建表脚本
-- 依据：《命名与模型约定》V1.2 §4/§5/§6、FR-32/FR-33、BR-08、NFR-05
-- 数据库：his_pharmacy_demo（MySQL 8.0.44，utf8mb4）
-- 说明：本脚本仅建立药房药库域 5 张表；处方主单/收费单由胡开鑫、范天辰域提供，
--       本域通过 prescription_id / settlement_id 关联，不越权建他域表。
-- =====================================================================
CREATE DATABASE IF NOT EXISTS his_pharmacy_demo
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE his_pharmacy_demo;

-- 1. 药品目录与当前库存（Drug）
CREATE TABLE IF NOT EXISTS drug (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  drug_code     VARCHAR(32)     NOT NULL COMMENT '药品编码',
  name_zh       VARCHAR(128)    NOT NULL COMMENT '中文名',
  name_en       VARCHAR(128)    NOT NULL COMMENT '英文名',
  spec          VARCHAR(64)     NOT NULL COMMENT '规格',
  unit          VARCHAR(16)     NOT NULL COMMENT '单位',
  unit_price    DECIMAL(10,2)   NOT NULL COMMENT '单价（元）',
  stock_quantity INT            NOT NULL DEFAULT 0 COMMENT '当前库存数量',
  enabled       TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '是否启用',
  created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_drug_code (drug_code),
  CONSTRAINT ck_drug_stock_non_negative CHECK (stock_quantity >= 0),
  CONSTRAINT ck_drug_unit_price_non_negative CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='药品目录与当前库存';

-- 2. 发药记录（DispenseRecord）：V1 一张处方最多一条有效发药记录
CREATE TABLE IF NOT EXISTS dispense_record (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  dispense_no    VARCHAR(32)     NOT NULL COMMENT '发药单号 DSP-yyyyMMdd-xxxx',
  prescription_id BIGINT UNSIGNED NOT NULL COMMENT '处方主单 ID（他域）',
  pharmacist_id  BIGINT UNSIGNED NOT NULL COMMENT '发药人（药房管理员）',
  dispensed_at   DATETIME        NOT NULL COMMENT '发药时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_dispense_no (dispense_no),
  UNIQUE KEY uk_dispense_prescription (prescription_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发药记录';

-- 3. 退药单（ReturnOrder）：药房核收时生成，V1 一张处方最多一张有效退药单
CREATE TABLE IF NOT EXISTS return_order (
  id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  return_no         VARCHAR(32)     NOT NULL COMMENT '退药单号 RT-yyyyMMdd-xxxx',
  dispense_record_id BIGINT UNSIGNED NOT NULL COMMENT '原发药记录 ID',
  prescription_id   BIGINT UNSIGNED NOT NULL COMMENT '处方主单 ID',
  settlement_id     BIGINT UNSIGNED NOT NULL COMMENT '原处方收费单 ID',
  pharmacist_id     BIGINT UNSIGNED NOT NULL COMMENT '核收人',
  status            VARCHAR(16)     NOT NULL DEFAULT 'WAIT_REFUND' COMMENT 'WAIT_REFUND / COMPLETED',
  reason            VARCHAR(255)    NOT NULL COMMENT '退药核收原因',
  accepted_at       DATETIME        NOT NULL COMMENT '核收时间',
  refunded_at       DATETIME        NULL COMMENT '收费员完成退费时间',
  refunded_by       BIGINT UNSIGNED NULL COMMENT '完成退费的收费员',
  PRIMARY KEY (id),
  UNIQUE KEY uk_return_no (return_no),
  UNIQUE KEY uk_return_prescription (prescription_id),
  CONSTRAINT ck_return_status CHECK (
    status IN ('WAIT_REFUND','COMPLETED')
    AND (status <> 'COMPLETED' OR refunded_at IS NOT NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='退药单（两阶段：核收 -> 待退费 -> 完成）';

-- 4. 退药明细（ReturnOrderItem）：V1 退回整张处方的全部明细
CREATE TABLE IF NOT EXISTS return_order_item (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  return_order_id    BIGINT UNSIGNED NOT NULL,
  drug_id            BIGINT UNSIGNED NOT NULL,
  drug_name_snapshot VARCHAR(128)    NOT NULL COMMENT '发药时药品名称快照',
  spec_snapshot      VARCHAR(64)     NOT NULL COMMENT '规格快照',
  quantity           INT             NOT NULL COMMENT '退回数量',
  PRIMARY KEY (id),
  CONSTRAINT ck_return_item_quantity_positive CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='退药明细';

-- 5. 库存流水（StockFlow）：只追加，不改不删
CREATE TABLE IF NOT EXISTS stock_flow (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  drug_id         BIGINT UNSIGNED NOT NULL,
  flow_type       VARCHAR(20)     NOT NULL COMMENT 'INBOUND/DISPENSE_OUT/RETURN_IN/ADJUST_INCREASE/ADJUST_DECREASE',
  quantity_change INT             NOT NULL COMMENT '带符号变动数量',
  before_quantity INT             NOT NULL COMMENT '变动前库存',
  after_quantity  INT             NOT NULL COMMENT '变动后库存',
  business_type   VARCHAR(32)     NOT NULL COMMENT 'DISPENSE_RECORD/RETURN_ORDER/MANUAL_INBOUND/STOCK_ADJUST',
  business_id     BIGINT UNSIGNED NULL COMMENT '关联业务单据 ID',
  operator_id     BIGINT UNSIGNED NOT NULL COMMENT '操作人',
  operator_role   VARCHAR(32)     NOT NULL COMMENT '操作角色',
  occurred_at     DATETIME        NOT NULL COMMENT '发生时间',
  remark          VARCHAR(255)    NOT NULL DEFAULT '',
  PRIMARY KEY (id),
  KEY idx_stock_flow_drug_time (drug_id, occurred_at),
  KEY idx_stock_flow_business (business_type, business_id),
  CONSTRAINT ck_stock_flow_type CHECK (
    flow_type IN ('INBOUND','DISPENSE_OUT','RETURN_IN','ADJUST_INCREASE','ADJUST_DECREASE')
  ),
  CONSTRAINT ck_stock_flow_balance CHECK (after_quantity = before_quantity + quantity_change),
  CONSTRAINT ck_stock_flow_non_negative CHECK (before_quantity >= 0 AND after_quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存流水（只追加）';
