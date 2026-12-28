-- =====================================================================
-- 药房药库域幂等重置脚本（测试前后均可重复执行）
-- 作用：清空 5 张表并恢复 02_seed_pharmacy.sql 的初始演示数据
-- 用法：mysql --default-character-set=utf8mb4 -uroot -p < 03_reset_pharmacy.sql
-- =====================================================================
USE his_pharmacy_demo;
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE return_order_item;
TRUNCATE TABLE return_order;
TRUNCATE TABLE dispense_record;
TRUNCATE TABLE stock_flow;
TRUNCATE TABLE drug;
SET FOREIGN_KEY_CHECKS = 1;

INSERT INTO drug (id, drug_code, name_zh, name_en, spec, unit, unit_price, stock_quantity, enabled) VALUES
  (1, 'D-AMOX', '阿莫西林胶囊（演示）', 'Amoxicillin Capsules (Demo)', '0.25g×24粒', '盒', 18.60, 120, 1),
  (2, 'D-IBU',  '布洛芬缓释胶囊（演示）', 'Ibuprofen Sustained-release Capsules (Demo)', '0.3g×20粒', '盒', 22.80, 86, 1),
  (3, 'D-MONT', '蒙脱石散（演示）', 'Montmorillonite Powder (Demo)', '3g×10袋', '盒', 19.50, 64, 1),
  (4, 'D-VC',   '维生素C片（演示）', 'Vitamin C Tablets (Demo)', '0.1g×100片', '瓶', 6.80, 42, 1),
  (5, 'D-CEF',  '头孢克肟分散片（演示）', 'Cefixime Dispersible Tablets (Demo)', '0.1g×8片', '盒', 32.50, 2, 1);
INSERT INTO dispense_record (id, dispense_no, prescription_id, pharmacist_id, dispensed_at) VALUES
  (1, 'DSP-20261227-0001', 1003, 7, '2026-12-27 18:30:00');
INSERT INTO stock_flow (id, drug_id, flow_type, quantity_change, before_quantity, after_quantity, business_type, business_id, operator_id, operator_role, occurred_at, remark) VALUES
  (1, 2, 'DISPENSE_OUT', -1, 87, 86, 'DISPENSE_RECORD', 1, 7, 'PHARMACIST', '2026-12-27 18:30:00', '初始演示数据：发药出库');
