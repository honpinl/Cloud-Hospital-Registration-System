-- 003_hospital_campus.sql
-- 成都多院区：院区主数据、院区公告、科室归属院区，并补充分院区示例科室/医生/排班。
-- 坐标为高德 GCJ-02（教学演示数据）；已有科室默认归属主院区（id=1），不改动既有排班/挂号数据。

CREATE TABLE hospital (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    hospital_code VARCHAR(30)   NOT NULL,
    name_zh       VARCHAR(80)   NOT NULL,
    name_en       VARCHAR(120)  NOT NULL,
    district      VARCHAR(40)   NOT NULL,
    address_zh    VARCHAR(200)  NOT NULL,
    address_en    VARCHAR(240)  NOT NULL,
    phone         VARCHAR(30)   NOT NULL,
    longitude     DECIMAL(10,6) NOT NULL COMMENT '高德 GCJ-02 经度',
    latitude      DECIMAL(10,6) NOT NULL COMMENT '高德 GCJ-02 纬度',
    intro_zh      VARCHAR(500)  NULL,
    intro_en      VARCHAR(600)  NULL,
    display_order INT           NOT NULL DEFAULT 0,
    enabled       TINYINT(1)    NOT NULL DEFAULT 1,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_hospital_code (hospital_code),
    KEY idx_hospital_enabled (enabled, display_order)
) ENGINE = InnoDB COMMENT = '院区主数据（成都多院区，坐标为高德 GCJ-02）';

CREATE TABLE hospital_announcement (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    hospital_id  BIGINT        NOT NULL,
    category     VARCHAR(20)   NOT NULL DEFAULT 'NOTICE' COMMENT 'NOTICE/CLOSURE/GUIDE',
    title_zh     VARCHAR(120)  NOT NULL,
    title_en     VARCHAR(160)  NOT NULL,
    content_zh   VARCHAR(1000) NOT NULL,
    content_en   VARCHAR(1200) NOT NULL,
    published_at DATETIME      NOT NULL,
    enabled      TINYINT(1)    NOT NULL DEFAULT 1,
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_hospital_announcement (hospital_id, enabled, published_at),
    CONSTRAINT fk_hospital_announcement_hospital FOREIGN KEY (hospital_id) REFERENCES hospital (id),
    CONSTRAINT chk_hospital_announcement_category CHECK (category IN ('NOTICE', 'CLOSURE', 'GUIDE'))
) ENGINE = InnoDB COMMENT = '院区公告/停诊通知/就医指南（教学演示）';

INSERT INTO hospital (id, hospital_code, name_zh, name_en, district, address_zh, address_en, phone, longitude, latitude, intro_zh, intro_en, display_order, enabled) VALUES
(1, 'MAIN', '东软云医院（主院区）', 'Dongruan Cloud Hospital (Main Campus)', '青羊区', '成都市青羊区人民中路二段86号（教学演示）', 'No. 86, Section 2, Renmin Middle Road, Qingyang District, Chengdu (teaching demo)', '028-8600-1001', 104.066500, 30.657500, '主院区位于成都市中心青羊区，设有全科、内科、外科及主要专病门诊，是教学演示的主要就医入口。', 'The main campus in Qingyang District offers general practice, internal medicine, surgery and specialty clinics, and is the primary teaching demo site.', 1, 1),
(2, 'GAOXIN', '东软云医院（高新院区）', 'Dongruan Cloud Hospital (Gaoxin Campus)', '高新区', '成都市高新区天府大道北段1700号（教学演示）', 'No. 1700, North Section of Tianfu Avenue, High-tech Zone, Chengdu (teaching demo)', '028-8600-2001', 104.068000, 30.568000, '高新院区位于成都高新区天府大道北段，重点提供内科与儿科门诊，服务城南居民。', 'The Gaoxin campus on Tianfu Avenue North in the High-tech Zone focuses on internal medicine and pediatric clinics for residents in southern Chengdu.', 2, 1),
(3, 'CHENGDONG', '东软云医院（城东院区）', 'Dongruan Cloud Hospital (Chengdong Campus)', '成华区', '成都市成华区建设北路二段4号（教学演示）', 'No. 4, Section 2, Jianshe North Road, Chenghua District, Chengdu (teaching demo)', '028-8600-3001', 104.105000, 30.676000, '城东院区位于成华区建设北路，开设内科与外科门诊，方便城东居民就近就医。', 'The Chengdong campus on Jianshe North Road in Chenghua District offers internal medicine and surgery clinics for residents in eastern Chengdu.', 3, 1);

INSERT INTO hospital_announcement (hospital_id, category, title_zh, title_en, content_zh, content_en, published_at, enabled) VALUES
(1, 'NOTICE', '主院区门诊作息时间提示', 'Main Campus Outpatient Hours', '主院区门诊工作时间为周一至周日 08:00-12:00、13:30-17:30（教学演示）。请通过预约挂号选择具体排班，并按预约时段提前 15 分钟到院。', 'Main campus outpatient hours are Monday to Sunday, 08:00-12:00 and 13:30-17:30 (teaching demo). Please book a schedule and arrive 15 minutes early.', DATE_SUB(NOW(), INTERVAL 2 HOUR), 1),
(1, 'GUIDE', '冬季就诊与防流感温馨提示', 'Winter Visit and Flu Prevention Tips', '冬季就诊请佩戴口罩、注意手卫生；如出现发热或明显呼吸道症状，请先到发热门诊或急诊分诊台由医护人员评估，不要依赖线上问答自行判断。', 'Please wear a mask and practise hand hygiene during winter visits. If you have fever or obvious respiratory symptoms, go to the fever clinic or emergency triage for assessment instead of relying on online Q&A.', DATE_SUB(NOW(), INTERVAL 1 DAY), 1),
(2, 'NOTICE', '高新院区试运行公告', 'Gaoxin Campus Soft Opening Notice', '高新院区内科门诊与儿科门诊已开始试运行，首批开放线上预约号源（教学演示数据）。院区停车位有限，建议优先选择地铁或公交前往。', 'Internal medicine and pediatric clinics at the Gaoxin campus are now in soft opening with online booking slots (teaching demo data). Parking is limited; public transport is recommended.', DATE_SUB(NOW(), INTERVAL 3 HOUR), 1),
(2, 'CLOSURE', '高新院区儿科周末停诊提醒', 'Gaoxin Pediatrics Weekend Closure Notice', '本周末高新院区儿科门诊临时停诊，已预约患者可通过“我的挂号”退号或改约其他院区（教学演示规则）。', 'The Gaoxin campus pediatric clinic is temporarily closed this weekend. Booked patients may cancel in My Registrations or choose another campus (teaching demo rule).', DATE_SUB(NOW(), INTERVAL 1 DAY), 1),
(3, 'NOTICE', '城东院区开诊公告', 'Chengdong Campus Opening Notice', '城东院区内科门诊与外科门诊正式开诊，欢迎城东居民通过线上预约或窗口挂号就诊。', 'Internal medicine and surgery clinics at the Chengdong campus are now open. Residents in eastern Chengdu can book online or at the registration window.', DATE_SUB(NOW(), INTERVAL 4 HOUR), 1),
(3, 'GUIDE', '城东院区检验采血时间说明', 'Chengdong Campus Blood Sampling Hours', '城东院区检验采血时间为每日 07:30-11:30（教学演示）。需空腹检查的患者请提前确认项目要求，并在缴费后按指引前往检验科。', 'Blood sampling at the Chengdong campus is available daily from 07:30 to 11:30 (teaching demo). Fasting patients should confirm test requirements and follow the guidance after payment.', DATE_SUB(NOW(), INTERVAL 2 DAY), 1);

ALTER TABLE department
    ADD COLUMN hospital_id BIGINT NOT NULL DEFAULT 1 COMMENT '所属院区（默认主院区）' AFTER specialty_id,
    ADD KEY idx_department_hospital (hospital_id),
    ADD CONSTRAINT fk_department_hospital FOREIGN KEY (hospital_id) REFERENCES hospital (id);

INSERT INTO department (dept_code, dept_type, name_zh, name_en, enabled, specialty_id, hospital_id) VALUES
('GX-INT', 'CLINICAL', '高新内科门诊', 'Gaoxin Internal Medicine Clinic', 1, 2, 2),
('GX-PED', 'CLINICAL', '高新儿科门诊', 'Gaoxin Pediatric Clinic', 1, 50, 2),
('CD-INT', 'CLINICAL', '城东内科门诊', 'Chengdong Internal Medicine Clinic', 1, 2, 3),
('CD-SUR', 'CLINICAL', '城东外科门诊', 'Chengdong Surgery Clinic', 1, 27, 3)
ON DUPLICATE KEY UPDATE
    name_zh = VALUES(name_zh), name_en = VALUES(name_en), enabled = VALUES(enabled),
    specialty_id = VALUES(specialty_id), hospital_id = VALUES(hospital_id);

INSERT INTO staff_account (staff_no, login_name, password_hash, name_zh, name_en, role_id, department_id, enabled) VALUES
('S0047', 'gx_doctor01', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '罗云帆', 'Dr. Luo Yunfan', 3, (SELECT id FROM department WHERE dept_code = 'GX-INT'), 1),
('S0048', 'gx_doctor02', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '苏念安', 'Dr. Su Nianan', 3, (SELECT id FROM department WHERE dept_code = 'GX-PED'), 1),
('S0049', 'cd_doctor01', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '陆知行', 'Dr. Lu Zhixing', 3, (SELECT id FROM department WHERE dept_code = 'CD-INT'), 1),
('S0050', 'cd_doctor02', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '许清和', 'Dr. Xu Qinghe', 3, (SELECT id FROM department WHERE dept_code = 'CD-SUR'), 1)
ON DUPLICATE KEY UPDATE
    name_zh = VALUES(name_zh), name_en = VALUES(name_en), role_id = VALUES(role_id),
    department_id = VALUES(department_id), enabled = VALUES(enabled);

INSERT IGNORE INTO doctor_profile (staff_id, level_code, level_rank)
SELECT id, 'ATTENDING', 2 FROM staff_account
WHERE login_name IN ('gx_doctor01', 'gx_doctor02', 'cd_doctor01', 'cd_doctor02');

INSERT IGNORE INTO schedule (doctor_id, department_id, work_date, period, total_slots, remaining_slots, registration_fee, enabled)
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'AM', 20, 20, 12.00, 1 FROM staff_account s WHERE s.login_name = 'gx_doctor01'
UNION ALL
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 20, 20, 12.00, 1 FROM staff_account s WHERE s.login_name = 'gx_doctor01'
UNION ALL
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'PM', 18, 18, 18.00, 1 FROM staff_account s WHERE s.login_name = 'gx_doctor02'
UNION ALL
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 18, 18, 18.00, 1 FROM staff_account s WHERE s.login_name = 'gx_doctor02'
UNION ALL
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 20, 20, 10.00, 1 FROM staff_account s WHERE s.login_name = 'cd_doctor01'
UNION ALL
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'AM', 20, 20, 10.00, 1 FROM staff_account s WHERE s.login_name = 'cd_doctor01'
UNION ALL
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 16, 16, 25.00, 1 FROM staff_account s WHERE s.login_name = 'cd_doctor02'
UNION ALL
SELECT s.id, s.department_id, DATE_ADD(CURDATE(), INTERVAL 6 DAY), 'AM', 16, 16, 25.00, 1 FROM staff_account s WHERE s.login_name = 'cd_doctor02';
