-- 005_remove_demo_hospitals.sql
-- 删除教学虚构院区（hospital / hospital_announcement）及 department.hospital_id 归属；
-- 保留教学模拟挂号的科室、医生、排班、既有挂号/通知历史，以及 004 新增的真实医院参考表（real_hospital*）。

ALTER TABLE department
    DROP FOREIGN KEY fk_department_hospital,
    DROP INDEX idx_department_hospital,
    DROP COLUMN hospital_id;

DROP TABLE hospital_announcement;
DROP TABLE hospital;

-- 去掉原虚构分院区名称，保留这些教学模拟科室及其既有排班/挂号历史。
UPDATE department SET name_zh = '教学模拟内科门诊（一）', name_en = 'Teaching Demo Internal Medicine Clinic 1' WHERE id = 45;
UPDATE department SET name_zh = '教学模拟儿科门诊（一）', name_en = 'Teaching Demo Pediatric Clinic 1' WHERE id = 46;
UPDATE department SET name_zh = '教学模拟内科门诊（二）', name_en = 'Teaching Demo Internal Medicine Clinic 2' WHERE id = 47;
UPDATE department SET name_zh = '教学模拟外科门诊（二）', name_en = 'Teaching Demo Surgery Clinic 2' WHERE id = 48;
