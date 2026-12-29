-- ============================================================
-- 东软云医院挂号系统 演示种子数据（全部为教学模拟数据）
-- 账号密码见 账号密码.txt / his/README.md
-- ============================================================
USE his_cloud;

-- 角色与菜单
INSERT INTO staff_role (id, role_code, name_zh, name_en, menu_codes) VALUES
(1, 'ROOT', '系统管理员', 'System Administrator', 'admin.staff,admin.roles,admin.logs,admin.dashboard,admin.schedules,admin.tech-items'),
(2, 'REGISTRATION_CASHIER', '挂号收费员', 'Registration Cashier', 'cashier.schedules,cashier.patients,cashier.registration,cashier.settlements,cashier.refunds,cashier.receipts,cashier.replacements'),
(3, 'OUTPATIENT_DOCTOR', '门诊医生', 'Outpatient Doctor', 'doctor.workbench,reports.center'),
(4, 'CHECK_DOCTOR', '检查医生', 'Examination Doctor', 'tech.workbench,reports.center'),
(5, 'LAB_DOCTOR', '检验医生', 'Laboratory Doctor', 'tech.workbench,reports.center'),
(6, 'TREATMENT_DOCTOR', '处置医生', 'Treatment Doctor', 'tech.workbench,reports.center'),
(7, 'PHARMACIST', '药房管理员', 'Pharmacist', 'pharmacy.workbench');

-- 基线已包含 001_dashboard_menu / 002_schedule_ops / 003_hospital_campus 的种子与结构；增量迁移记录见 db/migrations/
INSERT INTO schema_migration (version, description) VALUES
('001_dashboard_menu', 'ROOT dashboard menu'),
('002_schedule_ops', 'ROOT schedule operations unique slot key'),
('003_hospital_campus', 'Chengdu hospital campuses, announcements and department ownership'),
('004_report_review', 'A1 structured report review/release/alert');

-- 院区（成都三院区，坐标为高德 GCJ-02，教学演示数据）
INSERT INTO hospital (id, hospital_code, name_zh, name_en, district, address_zh, address_en, phone, longitude, latitude, intro_zh, intro_en, display_order, enabled) VALUES
(1, 'MAIN', '东软云医院（主院区）', 'Dongruan Cloud Hospital (Main Campus)', '青羊区', '成都市青羊区人民中路二段86号（教学演示）', 'No. 86, Section 2, Renmin Middle Road, Qingyang District, Chengdu (teaching demo)', '028-8600-1001', 104.066500, 30.657500, '主院区位于成都市中心青羊区，设有全科、内科、外科及主要专病门诊，是教学演示的主要就医入口。', 'The main campus in Qingyang District offers general practice, internal medicine, surgery and specialty clinics, and is the primary teaching demo site.', 1, 1),
(2, 'GAOXIN', '东软云医院（高新院区）', 'Dongruan Cloud Hospital (Gaoxin Campus)', '高新区', '成都市高新区天府大道北段1700号（教学演示）', 'No. 1700, North Section of Tianfu Avenue, High-tech Zone, Chengdu (teaching demo)', '028-8600-2001', 104.068000, 30.568000, '高新院区位于成都高新区天府大道北段，重点提供内科与儿科门诊，服务城南居民。', 'The Gaoxin campus on Tianfu Avenue North in the High-tech Zone focuses on internal medicine and pediatric clinics for residents in southern Chengdu.', 2, 1),
(3, 'CHENGDONG', '东软云医院（城东院区）', 'Dongruan Cloud Hospital (Chengdong Campus)', '成华区', '成都市成华区建设北路二段4号（教学演示）', 'No. 4, Section 2, Jianshe North Road, Chenghua District, Chengdu (teaching demo)', '028-8600-3001', 104.105000, 30.676000, '城东院区位于成华区建设北路，开设内科与外科门诊，方便城东居民就近就医。', 'The Chengdong campus on Jianshe North Road in Chenghua District offers internal medicine and surgery clinics for residents in eastern Chengdu.', 3, 1);

-- 院区公告与消息
INSERT INTO hospital_announcement (hospital_id, category, title_zh, title_en, content_zh, content_en, published_at, enabled) VALUES
(1, 'NOTICE', '主院区门诊作息时间提示', 'Main Campus Outpatient Hours', '主院区门诊工作时间为周一至周日 08:00-12:00、13:30-17:30（教学演示）。请通过预约挂号选择具体排班，并按预约时段提前 15 分钟到院。', 'Main campus outpatient hours are Monday to Sunday, 08:00-12:00 and 13:30-17:30 (teaching demo). Please book a schedule and arrive 15 minutes early.', DATE_SUB(NOW(), INTERVAL 2 HOUR), 1),
(1, 'GUIDE', '冬季就诊与防流感温馨提示', 'Winter Visit and Flu Prevention Tips', '冬季就诊请佩戴口罩、注意手卫生；如出现发热或明显呼吸道症状，请先到发热门诊或急诊分诊台由医护人员评估，不要依赖线上问答自行判断。', 'Please wear a mask and practise hand hygiene during winter visits. If you have fever or obvious respiratory symptoms, go to the fever clinic or emergency triage for assessment instead of relying on online Q&A.', DATE_SUB(NOW(), INTERVAL 1 DAY), 1),
(2, 'NOTICE', '高新院区试运行公告', 'Gaoxin Campus Soft Opening Notice', '高新院区内科门诊与儿科门诊已开始试运行，首批开放线上预约号源（教学演示数据）。院区停车位有限，建议优先选择地铁或公交前往。', 'Internal medicine and pediatric clinics at the Gaoxin campus are now in soft opening with online booking slots (teaching demo data). Parking is limited; public transport is recommended.', DATE_SUB(NOW(), INTERVAL 3 HOUR), 1),
(2, 'CLOSURE', '高新院区儿科周末停诊提醒', 'Gaoxin Pediatrics Weekend Closure Notice', '本周末高新院区儿科门诊临时停诊，已预约患者可通过“我的挂号”退号或改约其他院区（教学演示规则）。', 'The Gaoxin campus pediatric clinic is temporarily closed this weekend. Booked patients may cancel in My Registrations or choose another campus (teaching demo rule).', DATE_SUB(NOW(), INTERVAL 1 DAY), 1),
(3, 'NOTICE', '城东院区开诊公告', 'Chengdong Campus Opening Notice', '城东院区内科门诊与外科门诊正式开诊，欢迎城东居民通过线上预约或窗口挂号就诊。', 'Internal medicine and surgery clinics at the Chengdong campus are now open. Residents in eastern Chengdu can book online or at the registration window.', DATE_SUB(NOW(), INTERVAL 4 HOUR), 1),
(3, 'GUIDE', '城东院区检验采血时间说明', 'Chengdong Campus Blood Sampling Hours', '城东院区检验采血时间为每日 07:30-11:30（教学演示）。需空腹检查的患者请提前确认项目要求，并在缴费后按指引前往检验科。', 'Blood sampling at the Chengdong campus is available daily from 07:30 to 11:30 (teaching demo). Fasting patients should confirm test requirements and follow the guidance after payment.', DATE_SUB(NOW(), INTERVAL 2 DAY), 1);

-- 科室
-- 教学演示科室分类树：最多4级；只有叶子映射到实际可挂号科室；无科室的空节点显示暂未排班。
INSERT INTO specialty_category (id, parent_id, category_code, name_zh, name_en, level_no, sort_no, enabled) VALUES
(1, NULL, '03', '内科', 'Internal Medicine', 1, 1, 1),
(2, 1, '03.01', '内科门诊', 'Internal Medicine Clinic', 2, 2, 1),
(3, 1, '03.02', '心血管内科', 'Cardiovascular Medicine', 2, 3, 1),
(4, 3, '03.02.01', '高血压门诊', 'Hypertension Clinic', 3, 4, 1),
(5, 3, '03.02.02', '冠心病门诊', 'Coronary Heart Disease Clinic', 3, 5, 1),
(6, 5, '03.02.02.01', '冠心病随访门诊', 'Coronary Heart Disease Follow-up Clinic', 4, 6, 1),
(7, 3, '03.02.03', '心律失常门诊', 'Arrhythmia Clinic', 3, 7, 1),
(8, 1, '03.03', '消化内科', 'Gastroenterology', 2, 8, 1),
(9, 8, '03.03.01', '消化内科门诊', 'Gastroenterology Clinic', 3, 9, 1),
(10, 8, '03.03.02', '消化内镜门诊', 'Digestive Endoscopy Clinic', 3, 10, 1),
(11, 8, '03.03.03', '肝病随访门诊', 'Liver Disease Follow-up Clinic', 3, 11, 1),
(12, 1, '03.04', '呼吸内科', 'Respiratory Medicine', 2, 12, 1),
(13, 12, '03.04.01', '呼吸内科门诊', 'Respiratory Medicine Clinic', 3, 13, 1),
(14, 12, '03.04.02', '戒烟门诊', 'Smoking Cessation Clinic', 3, 14, 1),
(15, 12, '03.04.03', '肺结节随访门诊', 'Pulmonary Nodule Follow-up Clinic', 3, 15, 1),
(16, 1, '03.05', '神经内科', 'Neurology', 2, 16, 1),
(17, 16, '03.05.01', '神经内科门诊', 'Neurology Clinic', 3, 17, 1),
(18, 16, '03.05.02', '头痛专病门诊', 'Headache Specialty Clinic', 3, 18, 1),
(19, 16, '03.05.03', '脑卒中随访门诊', 'Stroke Follow-up Clinic', 3, 19, 1),
(20, 1, '03.06', '肾脏内科', 'Nephrology', 2, 20, 1),
(21, 20, '03.06.01', '肾脏病随访门诊', 'Kidney Disease Follow-up Clinic', 3, 21, 1),
(22, 1, '03.07', '内分泌科', 'Endocrinology', 2, 22, 1),
(23, 22, '03.07.01', '内分泌门诊', 'Endocrinology Clinic', 3, 23, 1),
(24, 22, '03.07.02', '糖尿病管理中心', 'Diabetes Care Center', 3, 24, 1),
(25, 24, '03.07.02.01', '糖尿病健康管理门诊', 'Diabetes Health Management Clinic', 4, 25, 1),
(26, NULL, '04', '外科', 'Surgery', 1, 26, 1),
(27, 26, '04.01', '外科门诊', 'Surgery Clinic', 2, 27, 1),
(28, 26, '04.02', '骨科', 'Orthopedics', 2, 28, 1),
(29, 28, '04.02.01', '脊柱外科', 'Spine Surgery', 3, 29, 1),
(30, 29, '04.02.01.01', '颈椎病专病门诊', 'Cervical Spondylosis Specialty Clinic', 4, 30, 1),
(31, 29, '04.02.01.02', '腰椎专病门诊', 'Lumbar Spine Specialty Clinic', 4, 31, 1),
(32, 28, '04.02.02', '关节外科门诊', 'Joint Surgery Clinic', 3, 32, 1),
(33, 28, '04.02.03', '创伤骨科门诊', 'Trauma Orthopedics Clinic', 3, 33, 1),
(34, 28, '04.02.04', '手足外科门诊', 'Hand and Foot Surgery Clinic', 3, 34, 1),
(35, 26, '04.03', '泌尿外科', 'Urology', 2, 35, 1),
(36, 35, '04.03.01', '泌尿外科门诊', 'Urology Clinic', 3, 36, 1),
(37, 26, '04.04', '胸外科', 'Thoracic Surgery', 2, 37, 1),
(38, 37, '04.04.01', '胸外科门诊', 'Thoracic Surgery Clinic', 3, 38, 1),
(39, 26, '04.05', '神经外科', 'Neurosurgery', 2, 39, 1),
(40, 39, '04.05.01', '神经外科门诊', 'Neurosurgery Clinic', 3, 40, 1),
(41, NULL, '05', '妇产科', 'Obstetrics & Gynecology', 1, 41, 1),
(42, 41, '05.01', '妇科', 'Gynecology', 2, 42, 1),
(43, 42, '05.01.01', '妇科门诊', 'Gynecology Clinic', 3, 43, 1),
(44, 42, '05.01.02', '妇科肿瘤随访门诊', 'Gynecologic Oncology Follow-up Clinic', 3, 44, 1),
(45, 41, '05.02', '产科', 'Obstetrics', 2, 45, 1),
(46, 45, '05.02.01', '产科门诊', 'Obstetrics Clinic', 3, 46, 1),
(47, 45, '05.02.02', '孕期营养门诊', 'Maternal Nutrition Clinic', 3, 47, 1),
(48, NULL, '07', '儿科', 'Pediatrics', 1, 48, 1),
(49, 48, '07.01', '儿内科', 'Pediatric Internal Medicine', 2, 49, 1),
(50, 49, '07.01.01', '儿童呼吸门诊', 'Pediatric Respiratory Clinic', 3, 50, 1),
(51, 49, '07.01.02', '儿童消化门诊', 'Pediatric Gastroenterology Clinic', 3, 51, 1),
(52, 48, '07.02', '儿童保健科', 'Child Health', 2, 52, 1),
(53, 52, '07.02.01', '儿童生长发育门诊', 'Child Growth and Development Clinic', 3, 53, 1),
(54, 52, '07.02.02', '儿童营养门诊', 'Pediatric Nutrition Clinic', 3, 54, 1),
(55, 48, '07.03', '新生儿科', 'Neonatology', 2, 55, 1),
(56, 55, '07.03.01', '新生儿随访门诊', 'Neonatal Follow-up Clinic', 3, 56, 1),
(57, NULL, '10', '眼科', 'Ophthalmology', 1, 57, 1),
(58, 57, '10.01', '眼底病科', 'Fundus Disease', 2, 58, 1),
(59, 58, '10.01.01', '眼底病门诊', 'Fundus Disease Clinic', 3, 59, 1),
(60, 58, '10.01.02', '糖尿病眼病门诊', 'Diabetic Eye Disease Clinic', 3, 60, 1),
(61, 57, '10.02', '视光科', 'Optometry', 2, 61, 1),
(62, 61, '10.02.01', '近视防控门诊', 'Myopia Prevention and Control Clinic', 3, 62, 1),
(63, 57, '10.03', '青光眼科', 'Glaucoma', 2, 63, 1),
(64, 63, '10.03.01', '青光眼随访门诊', 'Glaucoma Follow-up Clinic', 3, 64, 1),
(65, NULL, '11', '耳鼻咽喉科', 'Otorhinolaryngology', 1, 65, 1),
(66, 65, '11.01', '耳科', 'Otology', 2, 66, 1),
(67, 66, '11.01.01', '耳科门诊', 'Otology Clinic', 3, 67, 1),
(68, 66, '11.01.02', '耳鸣专病门诊', 'Tinnitus Specialty Clinic', 3, 68, 1),
(69, 65, '11.02', '鼻科', 'Rhinology', 2, 69, 1),
(70, 69, '11.02.01', '鼻科门诊', 'Rhinology Clinic', 3, 70, 1),
(71, 69, '11.02.02', '过敏性鼻炎门诊', 'Allergic Rhinitis Clinic', 3, 71, 1),
(72, 65, '11.03', '咽喉科', 'Laryngology', 2, 72, 1),
(73, 72, '11.03.01', '咽喉科门诊', 'Laryngology Clinic', 3, 73, 1),
(74, NULL, '12', '口腔科', 'Stomatology', 1, 74, 1),
(75, 74, '12.01', '口腔内科', 'Oral Medicine', 2, 75, 1),
(76, 75, '12.01.01', '牙体牙髓门诊', 'Endodontic and Operative Dentistry Clinic', 3, 76, 1),
(77, 75, '12.01.02', '牙周门诊', 'Periodontology Clinic', 3, 77, 1),
(78, 74, '12.02', '口腔正畸科', 'Orthodontics', 2, 78, 1),
(79, 78, '12.02.01', '口腔正畸门诊', 'Orthodontics Clinic', 3, 79, 1),
(80, 74, '12.03', '口腔颌面外科', 'Oral and Maxillofacial Surgery', 2, 80, 1),
(81, 80, '12.03.01', '口腔颌面外科门诊', 'Oral and Maxillofacial Surgery Clinic', 3, 81, 1),
(82, 74, '12.04', '口腔修复科', 'Prosthodontics', 2, 82, 1),
(83, 82, '12.04.01', '口腔修复门诊', 'Prosthodontics Clinic', 3, 83, 1),
(84, NULL, '13', '皮肤科', 'Dermatology', 1, 84, 1),
(85, 84, '13.01', '皮肤内科', 'Medical Dermatology', 2, 85, 1),
(86, 85, '13.01.01', '皮肤科门诊', 'Dermatology Clinic', 3, 86, 1),
(87, 85, '13.01.02', '湿疹专病门诊', 'Eczema Specialty Clinic', 3, 87, 1),
(88, 84, '13.02', '皮肤外科', 'Dermatologic Surgery', 2, 88, 1),
(89, 88, '13.02.01', '皮肤外科门诊', 'Dermatologic Surgery Clinic', 3, 89, 1),
(90, NULL, '50', '中医科', 'Traditional Chinese Medicine', 1, 90, 1),
(91, 90, '50.01', '中医内科', 'TCM Internal Medicine', 2, 91, 1),
(92, 91, '50.01.01', '中医内科门诊', 'TCM Internal Medicine Clinic', 3, 92, 1),
(93, 91, '50.01.02', '中医脾胃门诊', 'TCM Spleen and Stomach Clinic', 3, 93, 1),
(94, 90, '50.02', '针灸科', 'Acupuncture', 2, 94, 1),
(95, 94, '50.02.01', '针灸门诊', 'Acupuncture Clinic', 3, 95, 1),
(96, 90, '50.03', '推拿科', 'Tuina', 2, 96, 1),
(97, 96, '50.03.01', '推拿门诊', 'Tuina Clinic', 3, 97, 1),
(98, NULL, '21', '康复医学科', 'Rehabilitation Medicine', 1, 98, 1),
(99, 98, '21.01', '神经康复科', 'Neurological Rehabilitation', 2, 99, 1),
(100, 99, '21.01.01', '神经康复门诊', 'Neurological Rehabilitation Clinic', 3, 100, 1),
(101, 98, '21.02', '骨科康复科', 'Orthopedic Rehabilitation', 2, 101, 1),
(102, 101, '21.02.01', '骨科康复门诊', 'Orthopedic Rehabilitation Clinic', 3, 102, 1);

INSERT INTO department (id, dept_code, dept_type, name_zh, name_en, enabled, specialty_id) VALUES
(1, 'GEN', 'CLINICAL', '全科门诊', 'General Practice Clinic', 1, NULL),
(2, 'INT', 'CLINICAL', '内科门诊', 'Internal Medicine Clinic', 1, 2),
(3, 'SUR', 'CLINICAL', '外科门诊', 'Surgery Clinic', 1, 27),
(4, 'CHECK', 'CHECK', '医学检查科', 'Medical Examination Department', 1, NULL),
(5, 'LAB', 'LAB', '医学检验科', 'Clinical Laboratory', 1, NULL),
(6, 'TREAT', 'TREATMENT', '门诊处置室', 'Outpatient Treatment Room', 1, NULL),
(7, 'PHARM', 'PHARMACY', '门诊药房', 'Outpatient Pharmacy', 1, NULL),
(8, 'CASHIER', 'CLINICAL', '门诊收费处', 'Registration & Cashier Office', 1, NULL),
(9, 'CAR-HTN', 'CLINICAL', '高血压门诊', 'Hypertension Clinic', 1, 4),
(10, 'CAR-CAD-FU', 'CLINICAL', '冠心病随访门诊', 'Coronary Heart Disease Follow-up Clinic', 1, 6),
(11, 'CAR-ARR', 'CLINICAL', '心律失常门诊', 'Arrhythmia Clinic', 1, 7),
(12, 'GAS-OPD', 'CLINICAL', '消化内科门诊', 'Gastroenterology Clinic', 1, 9),
(13, 'GAS-ENDO', 'CLINICAL', '消化内镜门诊', 'Digestive Endoscopy Clinic', 1, 10),
(14, 'RESP-OPD', 'CLINICAL', '呼吸内科门诊', 'Respiratory Medicine Clinic', 1, 13),
(15, 'RESP-SMOKE', 'CLINICAL', '戒烟门诊', 'Smoking Cessation Clinic', 1, 14),
(16, 'NEU-OPD', 'CLINICAL', '神经内科门诊', 'Neurology Clinic', 1, 17),
(17, 'NEU-HEAD', 'CLINICAL', '头痛专病门诊', 'Headache Specialty Clinic', 1, 18),
(18, 'NEPH-FU', 'CLINICAL', '肾脏病随访门诊', 'Kidney Disease Follow-up Clinic', 1, 21),
(19, 'ENDO-OPD', 'CLINICAL', '内分泌门诊', 'Endocrinology Clinic', 1, 23),
(20, 'ENDO-DM', 'CLINICAL', '糖尿病健康管理门诊', 'Diabetes Health Management Clinic', 1, 25),
(21, 'ORTH-CSP', 'CLINICAL', '颈椎病专病门诊', 'Cervical Spondylosis Specialty Clinic', 1, 30),
(22, 'ORTH-LSP', 'CLINICAL', '腰椎专病门诊', 'Lumbar Spine Specialty Clinic', 1, 31),
(23, 'ORTH-JOINT', 'CLINICAL', '关节外科门诊', 'Joint Surgery Clinic', 1, 32),
(24, 'ORTH-TRAUMA', 'CLINICAL', '创伤骨科门诊', 'Trauma Orthopedics Clinic', 1, 33),
(25, 'ORTH-HAND', 'CLINICAL', '手足外科门诊', 'Hand and Foot Surgery Clinic', 1, 34),
(26, 'URO-OPD', 'CLINICAL', '泌尿外科门诊', 'Urology Clinic', 1, 36),
(27, 'THOR-OPD', 'CLINICAL', '胸外科门诊', 'Thoracic Surgery Clinic', 1, 38),
(28, 'NSUR-OPD', 'CLINICAL', '神经外科门诊', 'Neurosurgery Clinic', 1, 40),
(29, 'GYN-OPD', 'CLINICAL', '妇科门诊', 'Gynecology Clinic', 1, 43),
(30, 'OB-OPD', 'CLINICAL', '产科门诊', 'Obstetrics Clinic', 1, 46),
(31, 'PED-RESP', 'CLINICAL', '儿童呼吸门诊', 'Pediatric Respiratory Clinic', 1, 50),
(32, 'PED-GROW', 'CLINICAL', '儿童生长发育门诊', 'Child Growth and Development Clinic', 1, 53),
(33, 'OPH-FUNDUS', 'CLINICAL', '眼底病门诊', 'Fundus Disease Clinic', 1, 59),
(34, 'OPH-MYOPIA', 'CLINICAL', '近视防控门诊', 'Myopia Prevention and Control Clinic', 1, 62),
(35, 'ENT-EAR', 'CLINICAL', '耳科门诊', 'Otology Clinic', 1, 67),
(36, 'ENT-NOSE', 'CLINICAL', '鼻科门诊', 'Rhinology Clinic', 1, 70),
(37, 'DEN-ENDO', 'CLINICAL', '牙体牙髓门诊', 'Endodontic and Operative Dentistry Clinic', 1, 76),
(38, 'DEN-ORTHO', 'CLINICAL', '口腔正畸门诊', 'Orthodontics Clinic', 1, 79),
(39, 'DERM-OPD', 'CLINICAL', '皮肤科门诊', 'Dermatology Clinic', 1, 86),
(40, 'DERM-SURG', 'CLINICAL', '皮肤外科门诊', 'Dermatologic Surgery Clinic', 1, 89),
(41, 'TCM-INT', 'CLINICAL', '中医内科门诊', 'TCM Internal Medicine Clinic', 1, 92),
(42, 'TCM-ACU', 'CLINICAL', '针灸门诊', 'Acupuncture Clinic', 1, 95),
(43, 'REH-NEURO', 'CLINICAL', '神经康复门诊', 'Neurological Rehabilitation Clinic', 1, 100),
(44, 'REH-ORTHO', 'CLINICAL', '骨科康复门诊', 'Orthopedic Rehabilitation Clinic', 1, 102);

-- 分院区科室（主院区为默认值 1，以下为高新院区 2 / 城东院区 3）
INSERT INTO department (id, dept_code, dept_type, name_zh, name_en, enabled, specialty_id, hospital_id) VALUES
(45, 'GX-INT', 'CLINICAL', '高新内科门诊', 'Gaoxin Internal Medicine Clinic', 1, 2, 2),
(46, 'GX-PED', 'CLINICAL', '高新儿科门诊', 'Gaoxin Pediatric Clinic', 1, 50, 2),
(47, 'CD-INT', 'CLINICAL', '城东内科门诊', 'Chengdong Internal Medicine Clinic', 1, 2, 3),
(48, 'CD-SUR', 'CLINICAL', '城东外科门诊', 'Chengdong Surgery Clinic', 1, 27, 3);

-- 员工账号（密码为 PBKDF2 哈希；明文见 README）
INSERT INTO staff_account (id, staff_no, login_name, password_hash, name_zh, name_en, role_id, department_id, enabled) VALUES
(1, 'S0001', 'root', 'pbkdf2$120000$xQtnTcMYe8msPi5Uf49EUw==$JZ9mefcTEmZy9+5speQYps6NeYK623MreyU+VqFTiL4=', '系统管理员', 'Administrator', 1, NULL, 1),
(2, 'S0002', 'reg01', 'pbkdf2$120000$AIeK883vYJtolQj7SiO6TA==$NIRxJHQjQ/DcTEF/PjCOs2Lpvuwv08CDCNvYnxMH9Q8=', '王芳', 'Wang Fang', 2, 8, 1),
(3, 'S0003', 'doctor01', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '李医生', 'Dr. Li', 3, 1, 1),
(4, 'S0004', 'doctor02', 'pbkdf2$120000$CCabzYV0HV2KKuGLx4R41A==$CRF5b9h5ZaVwpBwZCbK+1aCZFfcG1U7SFOPVybDUTTc=', '陈医生', 'Dr. Chen', 3, 2, 1),
(5, 'S0005', 'doctor03', 'pbkdf2$120000$YQ1Zv6y1+gzCM2f4/jtuHQ==$+cBbjt61XbBP9DnOsMPMOiH87FEa5+zYj6ekydd0wj4=', '赵医生', 'Dr. Zhao', 3, 3, 1),
(6, 'S0006', 'check01', 'pbkdf2$120000$khicU8pAJzdI7cU5RbhdDw==$EU7NEwHVsiGovoQKy+4lLAkQQC/DnYi7HQdYjm8K35A=', '周检查', 'Zhou Check', 4, 4, 1),
(7, 'S0007', 'lab01', 'pbkdf2$120000$J4Lp6NLsW9azWo5Erjkk8g==$MTkmvFIYOOtaaPrYDOpw10VzZ+USdlepZk64KEK2WOI=', '吴检验', 'Wu Lab', 5, 5, 1),
(8, 'S0008', 'treat01', 'pbkdf2$120000$LjWJUE0cbrkCvpvPTX9L3Q==$YXJM55mibtCwUimBGbRGN/V2K2DuOP1b2iqMx18WCgw=', '郑处置', 'Zheng Treat', 6, 6, 1),
(9, 'S0009', 'pharm01', 'pbkdf2$120000$P7nwpxN41g8ikUymCBWveQ==$38X48ThZqzeXdS2GosetWaqCQgB8s+r1gMTXA0rewgw=', '孙药师', 'Sun Pharmacist', 7, 7, 1),
(10, 'S0010', 'reg_disabled', 'pbkdf2$120000$AIeK883vYJtolQj7SiO6TA==$NIRxJHQjQ/DcTEF/PjCOs2Lpvuwv08CDCNvYnxMH9Q8=', '停用测试号', 'Disabled Cashier', 2, 8, 0),
(11, 'S0011', 'doctor04', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '林知远', 'Dr. Lin Zhiyuan', 3, 9, 1),
(12, 'S0012', 'doctor05', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '苏婉清', 'Dr. Su Wanqing', 3, 10, 1),
(13, 'S0013', 'doctor06', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '周明哲', 'Dr. Zhou Mingzhe', 3, 11, 1),
(14, 'S0014', 'doctor07', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '何静怡', 'Dr. He Jingyi', 3, 12, 1),
(15, 'S0015', 'doctor08', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '郭承泽', 'Dr. Guo Chengze', 3, 13, 1),
(16, 'S0016', 'doctor09', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '沈雨桐', 'Dr. Shen Yutong', 3, 14, 1),
(17, 'S0017', 'doctor10', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '蒋思齐', 'Dr. Jiang Siqi', 3, 15, 1),
(18, 'S0018', 'doctor11', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '罗景行', 'Dr. Luo Jingxing', 3, 16, 1),
(19, 'S0019', 'doctor12', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '唐若溪', 'Dr. Tang Ruoxi', 3, 17, 1),
(20, 'S0020', 'doctor13', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '冯书恒', 'Dr. Feng Shuheng', 3, 18, 1),
(21, 'S0021', 'doctor14', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '许嘉宁', 'Dr. Xu Jianing', 3, 19, 1),
(22, 'S0022', 'doctor15', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '邓婧琪', 'Dr. Deng Jingqi', 3, 20, 1),
(23, 'S0023', 'doctor16', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '方启航', 'Dr. Fang Qihang', 3, 21, 1),
(24, 'S0024', 'doctor17', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '宋佳言', 'Dr. Song Jiayan', 3, 22, 1),
(25, 'S0025', 'doctor18', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '梁博文', 'Dr. Liang Bowen', 3, 23, 1),
(26, 'S0026', 'doctor19', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '蔡一诺', 'Dr. Cai Yinuo', 3, 24, 1),
(27, 'S0027', 'doctor20', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '丁思源', 'Dr. Ding Siyuan', 3, 25, 1),
(28, 'S0028', 'doctor21', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '顾清欢', 'Dr. Gu Qinghuan', 3, 26, 1),
(29, 'S0029', 'doctor22', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '韩子墨', 'Dr. Han Zimo', 3, 27, 1),
(30, 'S0030', 'doctor23', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '叶知秋', 'Dr. Ye Zhiqiu', 3, 28, 1),
(31, 'S0031', 'doctor24', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '江采宁', 'Dr. Jiang Caining', 3, 29, 1),
(32, 'S0032', 'doctor25', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '邵安然', 'Dr. Shao Anran', 3, 30, 1),
(33, 'S0033', 'doctor26', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '陆晨曦', 'Dr. Lu Chenxi', 3, 31, 1),
(34, 'S0034', 'doctor27', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '姚可心', 'Dr. Yao Kexin', 3, 32, 1),
(35, 'S0035', 'doctor28', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '温景川', 'Dr. Wen Jingchuan', 3, 33, 1),
(36, 'S0036', 'doctor29', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '龚语桐', 'Dr. Gong Yutong', 3, 34, 1),
(37, 'S0037', 'doctor30', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '秦书白', 'Dr. Qin Shubai', 3, 35, 1),
(38, 'S0038', 'doctor31', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '谢云舒', 'Dr. Xie Yunshu', 3, 36, 1),
(39, 'S0039', 'doctor32', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '袁思成', 'Dr. Yuan Sicheng', 3, 37, 1),
(40, 'S0040', 'doctor33', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '夏雨萌', 'Dr. Xia Yumeng', 3, 38, 1),
(41, 'S0041', 'doctor34', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '程一鸣', 'Dr. Cheng Yiming', 3, 39, 1),
(42, 'S0042', 'doctor35', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '白露', 'Dr. Bai Lu', 3, 40, 1),
(43, 'S0043', 'doctor36', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '向雪宁', 'Dr. Xiang Xuening', 3, 41, 1),
(44, 'S0044', 'doctor37', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '邵明远', 'Dr. Shao Mingyuan', 3, 42, 1),
(45, 'S0045', 'doctor38', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '曾嘉木', 'Dr. Zeng Jiamu', 3, 43, 1),
(46, 'S0046', 'doctor39', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '郝安然', 'Dr. Hao Anran', 3, 44, 1);

-- 分院区医生账号（密码同 doctor01：Doctor@2026，教学演示）
INSERT INTO staff_account (id, staff_no, login_name, password_hash, name_zh, name_en, role_id, department_id, enabled) VALUES
(47, 'S0047', 'gx_doctor01', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '罗云帆', 'Dr. Luo Yunfan', 3, 45, 1),
(48, 'S0048', 'gx_doctor02', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '苏念安', 'Dr. Su Nianan', 3, 46, 1),
(49, 'S0049', 'cd_doctor01', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '陆知行', 'Dr. Lu Zhixing', 3, 47, 1),
(50, 'S0050', 'cd_doctor02', 'pbkdf2$120000$cdAJ9mgNqNdUIVEjKgm1Dg==$k10NvKJ6ntRroRKo9AvSoGCARlnxZqUPlivskce2oAc=', '许清和', 'Dr. Xu Qinghe', 3, 48, 1);

-- 公众账号
INSERT INTO patient_account (id, login_name, password_hash, name, phone, email, status) VALUES
(1, 'public01', 'pbkdf2$120000$vDW0on6HxBWrki0hJDCzig==$1+ujyCPj/zq+cDEbfuKB171qzz/6estG3GM01Mvtrx0=', '王建国', '13800001111', 'wang@example.com', 'ENABLED'),
(2, 'public02', 'pbkdf2$120000$2hepik0yka2Dtpv0GF6WLA==$t8HuItbDRU6gPZW3Ms3bNTgDWA66uBqY2muMbsEe0GM=', '李梅', '13900002222', 'li@example.com', 'ENABLED');

-- 患者档案（模拟证件）
INSERT INTO patient (id, patient_no, patient_account_id, name, document_type, document_no, phone, gender, birth_date) VALUES
(1, 'P20260001', 1, '王建国', 'ID_CARD', '510101199001011234', '13800001111', 'MALE', '1990-01-01'),
(2, 'P20260002', 1, '王小雨', 'ID_CARD', '510101201501012345', '13800001111', 'FEMALE', '2015-01-01'),
(3, 'P20260003', 2, '李梅', 'PASSPORT', 'E12345678', '13900002222', 'FEMALE', '1988-05-20'),
(4, 'P20260004', NULL, '张伟', 'ID_CARD', '510101198506067890', '13700003333', 'MALE', '1985-06-06');

-- 展示偏好
INSERT INTO user_preference (patient_account_id, language, theme, font_size, elderly_mode) VALUES
(1, 'zh-CN', 'light', 'standard', 0),
(2, 'en-US', 'light', 'large', 0);

-- 排班号源（相对今天生成，保证任何一天演示都可用）
INSERT INTO schedule (id, doctor_id, department_id, work_date, period, total_slots, remaining_slots, registration_fee, enabled) VALUES
(1, 3, 1, CURDATE(), 'AM', 20, 19, 10.00, 1),
(2, 3, 1, CURDATE(), 'PM', 15, 15, 10.00, 1),
(3, 4, 2, CURDATE(), 'AM', 20, 20, 15.00, 1),
(4, 4, 2, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'AM', 20, 20, 15.00, 1),
(5, 5, 3, CURDATE(), 'PM', 10, 10, 20.00, 1),
(6, 3, 1, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'AM', 25, 25, 0.00, 1),
(7, 4, 2, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AM', 15, 1, 15.00, 1),
(8, 5, 3, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 12, 12, 50.00, 1),
(9, 3, 1, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'PM', 15, 15, 10.00, 1),
(10, 4, 2, DATE_SUB(CURDATE(), INTERVAL 3 DAY), 'AM', 20, 20, 15.00, 1),
(11, 5, 3, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'AM', 10, 10, 20.00, 0),
(12, 11, 9, DATE_ADD(CURDATE(), INTERVAL 0 DAY), 'AM', 16, 16, 12.00, 1),
(13, 11, 9, DATE_ADD(CURDATE(), INTERVAL 7 DAY), 'PM', 12, 10, 12.00, 1),
(14, 12, 10, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 18, 17, 15.00, 1),
(15, 12, 10, DATE_ADD(CURDATE(), INTERVAL 8 DAY), 'AM', 14, 11, 15.00, 1),
(16, 13, 11, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AM', 20, 18, 18.00, 1),
(17, 13, 11, DATE_ADD(CURDATE(), INTERVAL 9 DAY), 'PM', 16, 12, 18.00, 1),
(18, 14, 12, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 22, 19, 20.00, 1),
(19, 14, 12, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'AM', 12, 7, 20.00, 1),
(20, 15, 13, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 16, 12, 25.00, 1),
(21, 15, 13, DATE_ADD(CURDATE(), INTERVAL 11 DAY), 'PM', 14, 14, 25.00, 1),
(22, 16, 14, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 18, 18, 30.00, 1),
(23, 16, 14, DATE_ADD(CURDATE(), INTERVAL 12 DAY), 'AM', 16, 15, 30.00, 1),
(24, 17, 15, DATE_ADD(CURDATE(), INTERVAL 0 DAY), 'AM', 20, 19, 35.00, 1),
(25, 17, 15, DATE_ADD(CURDATE(), INTERVAL 13 DAY), 'PM', 12, 10, 35.00, 1),
(26, 18, 16, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 22, 20, 40.00, 1),
(27, 18, 16, DATE_ADD(CURDATE(), INTERVAL 7 DAY), 'AM', 14, 11, 40.00, 1),
(28, 19, 17, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AM', 16, 13, 12.00, 1),
(29, 19, 17, DATE_ADD(CURDATE(), INTERVAL 8 DAY), 'PM', 16, 12, 12.00, 1),
(30, 20, 18, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 18, 14, 15.00, 1),
(31, 20, 18, DATE_ADD(CURDATE(), INTERVAL 9 DAY), 'AM', 12, 7, 15.00, 1),
(32, 21, 19, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 20, 20, 18.00, 1),
(33, 21, 19, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'PM', 14, 14, 18.00, 1),
(34, 22, 20, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 22, 21, 20.00, 1),
(35, 22, 20, DATE_ADD(CURDATE(), INTERVAL 11 DAY), 'AM', 16, 15, 20.00, 1),
(36, 23, 21, DATE_ADD(CURDATE(), INTERVAL 0 DAY), 'AM', 16, 14, 25.00, 1),
(37, 23, 21, DATE_ADD(CURDATE(), INTERVAL 12 DAY), 'PM', 12, 10, 25.00, 1),
(38, 24, 22, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 18, 15, 30.00, 1),
(39, 24, 22, DATE_ADD(CURDATE(), INTERVAL 13 DAY), 'AM', 14, 11, 30.00, 1),
(40, 25, 23, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AM', 20, 16, 35.00, 1),
(41, 25, 23, DATE_ADD(CURDATE(), INTERVAL 7 DAY), 'PM', 16, 12, 35.00, 1),
(42, 26, 24, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 22, 22, 40.00, 1),
(43, 26, 24, DATE_ADD(CURDATE(), INTERVAL 8 DAY), 'AM', 12, 7, 40.00, 1),
(44, 27, 25, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 16, 15, 12.00, 1),
(45, 27, 25, DATE_ADD(CURDATE(), INTERVAL 9 DAY), 'PM', 14, 14, 12.00, 1),
(46, 28, 26, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 18, 16, 15.00, 1),
(47, 28, 26, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'AM', 16, 15, 15.00, 1),
(48, 29, 27, DATE_ADD(CURDATE(), INTERVAL 0 DAY), 'AM', 20, 17, 18.00, 1),
(49, 29, 27, DATE_ADD(CURDATE(), INTERVAL 11 DAY), 'PM', 12, 10, 18.00, 1),
(50, 30, 28, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 22, 18, 20.00, 1),
(51, 30, 28, DATE_ADD(CURDATE(), INTERVAL 12 DAY), 'AM', 14, 11, 20.00, 1),
(52, 31, 29, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AM', 16, 16, 25.00, 1),
(53, 31, 29, DATE_ADD(CURDATE(), INTERVAL 13 DAY), 'PM', 16, 12, 25.00, 1),
(54, 32, 30, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 18, 17, 30.00, 1),
(55, 32, 30, DATE_ADD(CURDATE(), INTERVAL 7 DAY), 'AM', 12, 7, 30.00, 1),
(56, 33, 31, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 20, 18, 35.00, 1),
(57, 33, 31, DATE_ADD(CURDATE(), INTERVAL 8 DAY), 'PM', 14, 14, 35.00, 1),
(58, 34, 32, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 22, 19, 40.00, 1),
(59, 34, 32, DATE_ADD(CURDATE(), INTERVAL 9 DAY), 'AM', 16, 15, 40.00, 1),
(60, 35, 33, DATE_ADD(CURDATE(), INTERVAL 0 DAY), 'AM', 16, 12, 12.00, 1),
(61, 35, 33, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'PM', 12, 10, 12.00, 1),
(62, 36, 34, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 18, 18, 15.00, 1),
(63, 36, 34, DATE_ADD(CURDATE(), INTERVAL 11 DAY), 'AM', 14, 11, 15.00, 1),
(64, 37, 35, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AM', 20, 19, 18.00, 1),
(65, 37, 35, DATE_ADD(CURDATE(), INTERVAL 12 DAY), 'PM', 16, 12, 18.00, 1),
(66, 38, 36, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 22, 20, 20.00, 1),
(67, 38, 36, DATE_ADD(CURDATE(), INTERVAL 13 DAY), 'AM', 12, 7, 20.00, 1),
(68, 39, 37, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 16, 13, 25.00, 1),
(69, 39, 37, DATE_ADD(CURDATE(), INTERVAL 7 DAY), 'PM', 14, 14, 25.00, 1),
(70, 40, 38, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 18, 14, 30.00, 1),
(71, 40, 38, DATE_ADD(CURDATE(), INTERVAL 8 DAY), 'AM', 16, 15, 30.00, 1),
(72, 41, 39, DATE_ADD(CURDATE(), INTERVAL 0 DAY), 'AM', 20, 20, 35.00, 1),
(73, 41, 39, DATE_ADD(CURDATE(), INTERVAL 9 DAY), 'PM', 12, 10, 35.00, 1),
(74, 42, 40, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 22, 21, 40.00, 1),
(75, 42, 40, DATE_ADD(CURDATE(), INTERVAL 10 DAY), 'AM', 14, 11, 40.00, 1),
(76, 43, 41, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AM', 16, 14, 12.00, 1),
(77, 43, 41, DATE_ADD(CURDATE(), INTERVAL 11 DAY), 'PM', 16, 12, 12.00, 1),
(78, 44, 42, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 18, 15, 15.00, 1),
(79, 44, 42, DATE_ADD(CURDATE(), INTERVAL 12 DAY), 'AM', 12, 7, 15.00, 1),
(80, 45, 43, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 20, 16, 18.00, 1),
(81, 45, 43, DATE_ADD(CURDATE(), INTERVAL 13 DAY), 'PM', 14, 14, 18.00, 1),
(82, 46, 44, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 22, 22, 20.00, 1),
(83, 46, 44, DATE_ADD(CURDATE(), INTERVAL 7 DAY), 'AM', 16, 15, 20.00, 1);

-- 分院区排班号源（相对今天生成；供院区地图选择后按院区预约）
INSERT INTO schedule (id, doctor_id, department_id, work_date, period, total_slots, remaining_slots, registration_fee, enabled) VALUES
(84, 47, 45, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'AM', 20, 20, 12.00, 1),
(85, 47, 45, DATE_ADD(CURDATE(), INTERVAL 4 DAY), 'AM', 20, 20, 12.00, 1),
(86, 48, 46, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'PM', 18, 18, 18.00, 1),
(87, 48, 46, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'PM', 18, 18, 18.00, 1),
(88, 49, 47, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'PM', 20, 20, 10.00, 1),
(89, 49, 47, DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'AM', 20, 20, 10.00, 1),
(90, 50, 48, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'PM', 16, 16, 25.00, 1),
(91, 50, 48, DATE_ADD(CURDATE(), INTERVAL 6 DAY), 'AM', 16, 16, 25.00, 1);

-- 医技项目目录
INSERT INTO tech_item (id, item_code, tech_type, department_id, name_zh, name_en, unit_price, enabled) VALUES
(1, 'CHECK-CT-CHEST', 'CHECK', 4, '胸部CT平扫', 'Chest CT Plain Scan', 120.00, 1),
(2, 'CHECK-US-ABD', 'CHECK', 4, '腹部彩超', 'Abdominal Ultrasound', 80.00, 1),
(3, 'LAB-CBC', 'LAB', 5, '血常规', 'Complete Blood Count', 25.00, 1),
(4, 'LAB-LFT', 'LAB', 5, '肝功能', 'Liver Function Test', 60.00, 1),
(5, 'TREAT-DEBRIDE', 'TREATMENT', 6, '清创缝合', 'Debridement and Suturing', 150.00, 1),
(6, 'TREAT-NEB', 'TREATMENT', 6, '雾化吸入', 'Nebulization', 40.00, 1);

-- 药品目录
INSERT INTO drug (id, drug_code, name_zh, name_en, spec, unit, unit_price, stock_quantity, enabled) VALUES
(1, 'D-AMOX', '阿莫西林胶囊', 'Amoxicillin Capsules', '0.25g*24粒', '盒', 12.50, 100, 1),
(2, 'D-IBU', '布洛芬缓释胶囊', 'Ibuprofen Sustained-release Capsules', '0.3g*20粒', '盒', 18.00, 80, 1),
(3, 'D-GMQL', '感冒清热颗粒', 'Ganmao Qingre Granules', '12g*10袋', '盒', 15.00, 60, 1),
(4, 'D-VC', '维生素C片', 'Vitamin C Tablets', '0.1g*100片', '瓶', 8.00, 50, 1);

-- ------------------------------------------------------------
-- 演示业务数据：一张已缴费待诊挂号单（王建国）及其收费/医技/处方样例
-- ------------------------------------------------------------
INSERT INTO registration (id, registration_no, patient_id, schedule_id, department_id, doctor_id, channel, queue_no, status, registration_fee, language, paid_at, created_at, updated_at)
VALUES (1, 'REG-DEMO-0001', 1, 1, 1, 3, 'WINDOW', '001', 'WAIT_CONSULTATION', 10.00, 'zh-CN', DATE_SUB(NOW(), INTERVAL 30 MINUTE), DATE_SUB(NOW(), INTERVAL 30 MINUTE), NOW());

-- 挂号费收费单（已收费）
INSERT INTO settlement (id, settlement_no, registration_id, source_type, source_id, receivable_amount, paid_amount, refunded_amount, status, selected_payment_method, selected_by, selected_at, payment_method, paid_by, paid_at, created_at, updated_at)
VALUES (1, 'STL-DEMO-0001', 1, 'REGISTRATION_FEE', 1, 10.00, 10.00, 0.00, 'PAID', 'SIMULATED_CASH', 2, DATE_SUB(NOW(), INTERVAL 30 MINUTE), 'SIMULATED_CASH', 2, DATE_SUB(NOW(), INTERVAL 30 MINUTE), DATE_SUB(NOW(), INTERVAL 30 MINUTE), NOW());
INSERT INTO charge_item (settlement_id, category, item_name_snapshot, unit_price_snapshot, quantity, amount)
VALUES (1, 'REGISTRATION_FEE', '挂号费（全科门诊·李医生）', 10.00, 1, 10.00);
INSERT INTO receipt (id, receipt_no, settlement_id, receipt_type, send_status) VALUES (1, 'RCP-DEMO-0001', 1, 'PAPER', 'GENERATED');

-- 医技申请 1：待缴费（CT），医生已选支付方式 模拟线上
INSERT INTO tech_order (id, order_no, registration_id, prescribing_doctor_id, executing_department_id, tech_type, status, total_amount, selected_payment_method, selected_by, selected_at) VALUES
(1, 'TO-DEMO-0001', 1, 3, 4, 'CHECK', 'WAIT_PAY', 120.00, 'SIMULATED_ONLINE', 3, DATE_SUB(NOW(), INTERVAL 20 MINUTE));
INSERT INTO tech_order_item (tech_order_id, tech_item_id, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(1, 1, '胸部CT平扫', 120.00, 1, 120.00);
INSERT INTO settlement (id, settlement_no, registration_id, source_type, source_id, receivable_amount, paid_amount, refunded_amount, status, selected_payment_method, selected_by, selected_at) VALUES
(2, 'STL-DEMO-0002', 1, 'TECH_ORDER', 1, 120.00, 0.00, 0.00, 'WAIT_PAY', 'SIMULATED_ONLINE', 3, DATE_SUB(NOW(), INTERVAL 20 MINUTE));
INSERT INTO charge_item (settlement_id, category, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(2, 'TECH_ORDER', '胸部CT平扫', 120.00, 1, 120.00);

-- 医技申请 2：已缴费待执行、尚未开始执行（可退费，需后果告知）
INSERT INTO tech_order (id, order_no, registration_id, prescribing_doctor_id, executing_department_id, tech_type, status, total_amount, selected_payment_method, selected_by, selected_at, started_at) VALUES
(2, 'TO-DEMO-0002', 1, 3, 5, 'LAB', 'WAIT_EXECUTE', 25.00, 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 40 MINUTE), NULL);
INSERT INTO tech_order_item (tech_order_id, tech_item_id, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(2, 3, '血常规', 25.00, 1, 25.00);
INSERT INTO settlement (id, settlement_no, registration_id, source_type, source_id, receivable_amount, paid_amount, refunded_amount, status, selected_payment_method, selected_by, selected_at, payment_method, paid_by, paid_at) VALUES
(3, 'STL-DEMO-0003', 1, 'TECH_ORDER', 2, 25.00, 25.00, 0.00, 'PAID', 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 40 MINUTE), 'SIMULATED_CASH', 2, DATE_SUB(NOW(), INTERVAL 35 MINUTE));
INSERT INTO charge_item (settlement_id, category, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(3, 'TECH_ORDER', '血常规', 25.00, 1, 25.00);
INSERT INTO receipt (id, receipt_no, settlement_id, receipt_type, send_status) VALUES (2, 'RCP-DEMO-0002', 3, 'PAPER', 'GENERATED');

-- 医技申请 3：已开始执行（不可退费，用于 BR-07/BR-10 负向验收）
INSERT INTO tech_order (id, order_no, registration_id, prescribing_doctor_id, executing_department_id, tech_type, status, total_amount, selected_payment_method, selected_by, selected_at, started_at, started_by) VALUES
(3, 'TO-DEMO-0003', 1, 3, 6, 'TREATMENT', 'WAIT_EXECUTE', 150.00, 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 50 MINUTE), DATE_SUB(NOW(), INTERVAL 5 MINUTE), 8);
INSERT INTO tech_order_item (tech_order_id, tech_item_id, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(3, 5, '清创缝合', 150.00, 1, 150.00);
INSERT INTO settlement (id, settlement_no, registration_id, source_type, source_id, receivable_amount, paid_amount, refunded_amount, status, selected_payment_method, selected_by, selected_at, payment_method, paid_by, paid_at) VALUES
(4, 'STL-DEMO-0004', 1, 'TECH_ORDER', 3, 150.00, 150.00, 0.00, 'PAID', 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 50 MINUTE), 'SIMULATED_CASH', 2, DATE_SUB(NOW(), INTERVAL 45 MINUTE));
INSERT INTO charge_item (settlement_id, category, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(4, 'TECH_ORDER', '清创缝合', 150.00, 1, 150.00);
INSERT INTO receipt (id, receipt_no, settlement_id, receipt_type, send_status) VALUES (3, 'RCP-DEMO-0003', 4, 'PAPER', 'GENERATED');

-- 处方 1：待缴费，医生已选 模拟现金
INSERT INTO prescription (id, prescription_no, registration_id, doctor_id, status, total_amount, selected_payment_method, selected_by, selected_at) VALUES
(1, 'RX-DEMO-0001', 1, 3, 'WAIT_PAY', 43.00, 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 15 MINUTE));
INSERT INTO prescription_item (prescription_id, drug_id, drug_name_snapshot, spec_snapshot, unit_price_snapshot, quantity, usage_method, dosage, frequency, days, amount) VALUES
(1, 1, '阿莫西林胶囊', '0.25g*24粒', 12.50, 2, '口服', '0.5g', '每日3次', 5, 25.00),
(1, 2, '布洛芬缓释胶囊', '0.3g*20粒', 18.00, 1, '口服', '0.3g', '必要时', 3, 18.00);
INSERT INTO settlement (id, settlement_no, registration_id, source_type, source_id, receivable_amount, paid_amount, refunded_amount, status, selected_payment_method, selected_by, selected_at) VALUES
(5, 'STL-DEMO-0005', 1, 'PRESCRIPTION', 1, 43.00, 0.00, 0.00, 'WAIT_PAY', 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 15 MINUTE));
INSERT INTO charge_item (settlement_id, category, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(5, 'PRESCRIPTION', '阿莫西林胶囊 0.25g*24粒', 12.50, 2, 25.00),
(5, 'PRESCRIPTION', '布洛芬缓释胶囊 0.3g*20粒', 18.00, 1, 18.00);

-- 处方 2：已缴费待发药（可直接退费）
INSERT INTO prescription (id, prescription_no, registration_id, doctor_id, status, total_amount, selected_payment_method, selected_by, selected_at) VALUES
(2, 'RX-DEMO-0002', 1, 3, 'WAIT_DISPENSE', 15.00, 'SIMULATED_ONLINE', 3, DATE_SUB(NOW(), INTERVAL 25 MINUTE));
INSERT INTO prescription_item (prescription_id, drug_id, drug_name_snapshot, spec_snapshot, unit_price_snapshot, quantity, usage_method, dosage, frequency, days, amount) VALUES
(2, 3, '感冒清热颗粒', '12g*10袋', 15.00, 1, '口服', '12g', '每日2次', 3, 15.00);
INSERT INTO settlement (id, settlement_no, registration_id, source_type, source_id, receivable_amount, paid_amount, refunded_amount, status, selected_payment_method, selected_by, selected_at, payment_method, paid_by, paid_at) VALUES
(6, 'STL-DEMO-0006', 1, 'PRESCRIPTION', 2, 15.00, 15.00, 0.00, 'PAID', 'SIMULATED_ONLINE', 3, DATE_SUB(NOW(), INTERVAL 25 MINUTE), 'SIMULATED_ONLINE', 2, DATE_SUB(NOW(), INTERVAL 22 MINUTE));
INSERT INTO charge_item (settlement_id, category, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(6, 'PRESCRIPTION', '感冒清热颗粒 12g*10袋', 15.00, 1, 15.00);
INSERT INTO receipt (id, receipt_no, settlement_id, receipt_type, send_status) VALUES (4, 'RCP-DEMO-0004', 6, 'PAPER', 'GENERATED');

-- 处方 3：已发药 + 药房已核收退药单（待收费员联动退费）
INSERT INTO prescription (id, prescription_no, registration_id, doctor_id, status, total_amount, selected_payment_method, selected_by, selected_at, dispensed_at) VALUES
(3, 'RX-DEMO-0003', 1, 3, 'DISPENSED', 8.00, 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 60 MINUTE), DATE_SUB(NOW(), INTERVAL 10 MINUTE));
INSERT INTO prescription_item (prescription_id, drug_id, drug_name_snapshot, spec_snapshot, unit_price_snapshot, quantity, usage_method, dosage, frequency, days, amount) VALUES
(3, 4, '维生素C片', '0.1g*100片', 8.00, 1, '口服', '0.1g', '每日1次', 7, 8.00);
INSERT INTO settlement (id, settlement_no, registration_id, source_type, source_id, receivable_amount, paid_amount, refunded_amount, status, selected_payment_method, selected_by, selected_at, payment_method, paid_by, paid_at) VALUES
(7, 'STL-DEMO-0007', 1, 'PRESCRIPTION', 3, 8.00, 8.00, 0.00, 'PAID', 'SIMULATED_CASH', 3, DATE_SUB(NOW(), INTERVAL 60 MINUTE), 'SIMULATED_CASH', 2, DATE_SUB(NOW(), INTERVAL 58 MINUTE));
INSERT INTO charge_item (settlement_id, category, item_name_snapshot, unit_price_snapshot, quantity, amount) VALUES
(7, 'PRESCRIPTION', '维生素C片 0.1g*100片', 8.00, 1, 8.00);
INSERT INTO receipt (id, receipt_no, settlement_id, receipt_type, send_status) VALUES (5, 'RCP-DEMO-0005', 7, 'PAPER', 'GENERATED');
INSERT INTO dispense_record (id, dispense_no, prescription_id, pharmacist_id, dispensed_at) VALUES
(1, 'DSP-DEMO-0001', 3, 9, DATE_SUB(NOW(), INTERVAL 10 MINUTE));
INSERT INTO return_order (id, return_no, dispense_record_id, prescription_id, settlement_id, pharmacist_id, status, reason, accepted_at) VALUES
(1, 'RO-DEMO-0001', 1, 3, 7, 9, 'WAIT_REFUND', '患者要求退药', DATE_SUB(NOW(), INTERVAL 2 MINUTE));
INSERT INTO return_order_item (return_order_id, drug_id, drug_name_snapshot, quantity) VALUES
(1, 4, '维生素C片', 1);
INSERT INTO stock_flow (drug_id, flow_type, quantity_change, before_quantity, after_quantity, business_type, business_id, operator_id, occurred_at) VALUES
(4, 'RETURN_IN', 1, 49, 50, 'RETURN_ORDER', 1, 9, DATE_SUB(NOW(), INTERVAL 2 MINUTE));

-- 初始审计日志
INSERT INTO business_log (business_type, business_id, action, from_status, to_status, operator_type, operator_id, operator_name, patient_id, registration_id, amount, remark, occurred_at) VALUES
('REGISTRATION', 1, 'CREATE', NULL, 'WAIT_PAY', 'STAFF', 2, '王芳', 1, 1, 10.00, '演示种子：窗口挂号', DATE_SUB(NOW(), INTERVAL 30 MINUTE)),
('SETTLEMENT', 1, 'PAY', 'WAIT_PAY', 'PAID', 'STAFF', 2, '王芳', 1, 1, 10.00, '演示种子：挂号费收费', DATE_SUB(NOW(), INTERVAL 30 MINUTE)),
('REGISTRATION', 1, 'PAY', 'WAIT_PAY', 'WAIT_CONSULTATION', 'STAFF', 2, '王芳', 1, 1, NULL, '演示种子：挂号费支付成功进入待诊', DATE_SUB(NOW(), INTERVAL 30 MINUTE));

-- ------------------------------------------------------------
-- P1-B 教学候选默认规则（非正式业务口径，可改表配置；不是已确认的P-08/P-09数值）
-- ------------------------------------------------------------
INSERT INTO p1b_policy (id, initial_score, no_show_deduction, restrict_threshold, restriction_days, recovery_bonus, duplicate_scope, duplicate_mode, note) VALUES
(1, 100, 20, 80, 30, 5, 'SAME_DAY', 'WARN_CONFIRM', '教学候选默认：初始100；爽约-20；低于80限制公众线上预约30天；完成一次就诊+5至多100；同日重复仅提示，确认后允许。须业务负责人正式确认，非P-08/P-09已确认值。');

INSERT INTO doctor_profile (staff_id, level_code, level_rank)
SELECT id,
       CASE login_name WHEN 'doctor03' THEN 'CHIEF' WHEN 'doctor02' THEN 'ASSOCIATE_CHIEF' WHEN 'doctor16' THEN 'ASSOCIATE_CHIEF' ELSE 'ATTENDING' END,
       CASE login_name WHEN 'doctor03' THEN 4 WHEN 'doctor02' THEN 3 WHEN 'doctor16' THEN 3 ELSE 2 END
FROM staff_account WHERE role_id = 3;

INSERT INTO patient_credit (patient_id, score, restricted_until) VALUES
(1, 100, NULL), (2, 100, NULL), (3, 100, NULL), (4, 100, NULL);
