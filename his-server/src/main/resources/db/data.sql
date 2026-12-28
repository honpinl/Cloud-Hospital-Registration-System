-- ============================================================
-- 东软云医院挂号系统 演示种子数据（全部为教学模拟数据）
-- 账号密码见 账号密码.txt / his/README.md
-- ============================================================
USE his_cloud;

-- 角色与菜单
INSERT INTO staff_role (id, role_code, name_zh, name_en, menu_codes) VALUES
(1, 'ROOT', '系统管理员', 'System Administrator', 'admin.staff,admin.roles,admin.logs'),
(2, 'REGISTRATION_CASHIER', '挂号收费员', 'Registration Cashier', 'cashier.schedules,cashier.patients,cashier.registration,cashier.settlements,cashier.refunds,cashier.receipts'),
(3, 'OUTPATIENT_DOCTOR', '门诊医生', 'Outpatient Doctor', 'doctor.workbench'),
(4, 'CHECK_DOCTOR', '检查医生', 'Examination Doctor', 'tech.workbench'),
(5, 'LAB_DOCTOR', '检验医生', 'Laboratory Doctor', 'tech.workbench'),
(6, 'TREATMENT_DOCTOR', '处置医生', 'Treatment Doctor', 'tech.workbench'),
(7, 'PHARMACIST', '药房管理员', 'Pharmacist', 'pharmacy.workbench');

-- 科室
INSERT INTO department (id, dept_code, dept_type, name_zh, name_en, enabled) VALUES
(1, 'GEN', 'CLINICAL', '全科门诊', 'General Practice Clinic', 1),
(2, 'INT', 'CLINICAL', '内科门诊', 'Internal Medicine Clinic', 1),
(3, 'SUR', 'CLINICAL', '外科门诊', 'Surgery Clinic', 1),
(4, 'CHECK', 'CHECK', '医学检查科', 'Medical Examination Department', 1),
(5, 'LAB', 'LAB', '医学检验科', 'Clinical Laboratory', 1),
(6, 'TREAT', 'TREATMENT', '门诊处置室', 'Outpatient Treatment Room', 1),
(7, 'PHARM', 'PHARMACY', '门诊药房', 'Outpatient Pharmacy', 1),
(8, 'CASHIER', 'CLINICAL', '门诊收费处', 'Registration & Cashier Office', 1);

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
(10, 'S0010', 'reg_disabled', 'pbkdf2$120000$AIeK883vYJtolQj7SiO6TA==$NIRxJHQjQ/DcTEF/PjCOs2Lpvuwv08CDCNvYnxMH9Q8=', '停用测试号', 'Disabled Cashier', 2, 8, 0);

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
(11, 5, 3, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'AM', 10, 10, 20.00, 0);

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
