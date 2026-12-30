-- 011_fix_replacement_and_review_flow.sql
-- 修复 P1-B 替诊无候选（真实医院教学医生等级梯队 + 同医院范围约束由后端同步实现）
-- 以及 A2 审方：医生作废未缴费处方后待审记录残留 PENDING、医生回应复用 review_comment 字段的问题。

-- 1) 为龙泉驿区真实医院教学医生建立等级梯队（同一医院内主任/副主任/主治，严格更高等级候选可用）
UPDATE doctor_profile dp
JOIN (
    SELECT a.id AS staff_id,
           ROW_NUMBER() OVER (PARTITION BY d.real_hospital_id ORDER BY a.id) AS rn,
           COUNT(*) OVER (PARTITION BY d.real_hospital_id) AS cnt
    FROM staff_account a
    JOIN department d ON d.id = a.department_id
    WHERE a.role_id = 3 AND a.enabled = 1 AND d.enabled = 1 AND d.real_hospital_id IS NOT NULL
) x ON x.staff_id = dp.staff_id
SET dp.level_code = CASE
        -- 每院最后一位医生为主任（最高等级替换候选），首位医生保持主治，保证默认/热门医生有更高等级候选。
        WHEN x.rn = x.cnt THEN 'CHIEF'
        WHEN x.rn >= 2 AND x.rn <= GREATEST(4, FLOOR(x.cnt * 0.25) + 1) THEN 'ASSOCIATE_CHIEF'
        ELSE 'ATTENDING' END,
    dp.level_rank = CASE
        WHEN x.rn = x.cnt THEN 4
        WHEN x.rn >= 2 AND x.rn <= GREATEST(4, FLOOR(x.cnt * 0.25) + 1) THEN 3
        ELSE 2 END;

-- 2) A2 审方：医生回应使用独立列 doctor_response，不再写入药师审方意见 review_comment
ALTER TABLE prescription_review
    ADD COLUMN doctor_response VARCHAR(500) NULL AFTER review_comment;

-- 3) A2 审方新增 CANCELLED 终态：医生作废未缴费处方时同步关闭 PENDING 待审记录（不再永久卡在药师待审队列）
ALTER TABLE prescription_review DROP CHECK chk_rx_review_status;
ALTER TABLE prescription_review
    ADD CONSTRAINT chk_rx_review_status CHECK (status IN ('PENDING','APPROVED','RETURNED','CANCELLED'));

-- 4) 历史数据修复：把已重提 PENDING 版本中误存在 review_comment 的医生回应迁到 doctor_response
UPDATE prescription_review
SET doctor_response = review_comment, review_comment = NULL
WHERE status = 'PENDING' AND review_comment IS NOT NULL AND review_comment <> '';

-- 5) 历史数据修复：清理已作废处方对应但仍为 PENDING 的审方记录
UPDATE prescription_review r
JOIN prescription p ON p.id = r.prescription_id
SET r.status = 'CANCELLED'
WHERE r.status = 'PENDING' AND p.status = 'VOIDED';
