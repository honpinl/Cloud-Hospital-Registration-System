-- 002_schedule_ops
-- P1-C 排班运营：
-- 1) 为 schedule 增加“同医生+同日+同时段唯一”约束（uk_schedule_doctor_slot，幂等检查）；
-- 2) 向 ROOT 角色菜单追加 admin.schedules（幂等，避免重复追加）。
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

UPDATE staff_role
SET menu_codes = CASE
        WHEN menu_codes IS NULL OR TRIM(menu_codes) = '' THEN 'admin.schedules'
        ELSE CONCAT(menu_codes, ',admin.schedules')
    END
WHERE role_code = 'ROOT'
  AND FIND_IN_SET('admin.schedules', COALESCE(menu_codes, '')) = 0;
