-- 002_schedule_ops
-- P1-C 排班运营：为 schedule 增加“同医生+同日+同时段唯一”约束（uk_schedule_doctor_slot）。
-- 幂等：全新 init-db 已在 schema.sql 中创建该唯一键，本迁移仅用于已有数据库补齐索引。
SET @has_uk := (
    SELECT COUNT(*)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'schedule'
      AND index_name = 'uk_schedule_doctor_slot'
);
SET @sql := IF(
    @has_uk = 0,
    'ALTER TABLE schedule ADD UNIQUE KEY uk_schedule_doctor_slot (doctor_id, work_date, period)',
    'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
