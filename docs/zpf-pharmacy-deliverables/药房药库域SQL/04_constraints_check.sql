-- =====================================================================
-- 药房药库域 12 条约束实测用例（7 CHECK + 5 UNIQUE）
-- 说明：本文件为可审阅的用例清单；实际逐条执行与断言由 sql-check.py 完成，
--       每条违规写入都必须被 MySQL 8.0.44 拦截，结果见 logs/sql-constraints-check.log。
-- 覆盖：C1~C7 CHECK 约束、C8~C12 唯一约束
-- =====================================================================

-- C1 ck_drug_stock_non_negative：库存写入负数
-- INSERT INTO drug (drug_code,name_zh,name_en,spec,unit,unit_price,stock_quantity) VALUES ('C-01','测试','Test','1g','盒',1.00,-1);

-- C2 ck_drug_unit_price_non_negative：单价写入负数
-- INSERT INTO drug (drug_code,name_zh,name_en,spec,unit,unit_price,stock_quantity) VALUES ('C-02','测试','Test','1g','盒',-0.01,0);

-- C3 ck_return_status：退药单直接写 COMPLETED 但无退费时间
-- INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at,refunded_at)
-- VALUES ('RT-C03',1,9003,8003,7,'COMPLETED','测试',NOW(),NULL);

-- C4 ck_return_item_quantity_positive：退药明细数量为 0
-- INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at)
-- VALUES ('RT-C04',1,9004,8004,7,'WAIT_REFUND','测试',NOW());
-- INSERT INTO return_order_item (return_order_id,drug_id,drug_name_snapshot,spec_snapshot,quantity)
-- VALUES (LAST_INSERT_ID(),2,'布洛芬缓释胶囊（演示）','0.3g×20粒',0);

-- C5 ck_stock_flow_type：非法流水类型
-- INSERT INTO stock_flow (drug_id,flow_type,quantity_change,before_quantity,after_quantity,business_type,operator_id,operator_role,occurred_at)
-- VALUES (2,'DISPENSE',-1,86,85,'DISPENSE_RECORD',7,'PHARMACIST',NOW());

-- C6 ck_stock_flow_balance：前后数量与变动量不平
-- INSERT INTO stock_flow (drug_id,flow_type,quantity_change,before_quantity,after_quantity,business_type,operator_id,operator_role,occurred_at)
-- VALUES (2,'DISPENSE_OUT',-1,86,86,'DISPENSE_RECORD',7,'PHARMACIST',NOW());

-- C7 ck_stock_flow_non_negative：流水出现负库存
-- INSERT INTO stock_flow (drug_id,flow_type,quantity_change,before_quantity,after_quantity,business_type,operator_id,operator_role,occurred_at)
-- VALUES (2,'ADJUST_DECREASE',-1,0,-1,'STOCK_ADJUST',7,'PHARMACIST',NOW());

-- C8 uk_drug_code：药品编码重复
-- INSERT INTO drug (drug_code,name_zh,name_en,spec,unit,unit_price,stock_quantity) VALUES ('D-VC','重复编码','Dup','1g','瓶',1.00,0);

-- C9 uk_dispense_no：发药单号重复
-- INSERT INTO dispense_record (dispense_no,prescription_id,pharmacist_id,dispensed_at) VALUES ('DSP-20261227-0001',9999,7,NOW());

-- C10 uk_dispense_prescription：同一处方第二条发药记录
-- INSERT INTO dispense_record (dispense_no,prescription_id,pharmacist_id,dispensed_at) VALUES ('DSP-C10',1003,7,NOW());

-- C11 uk_return_no：退药单号重复
-- INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at)
-- VALUES ('RT-C11',1,9111,8111,7,'WAIT_REFUND','测试',NOW());
-- INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at)
-- VALUES ('RT-C11',1,9112,8112,7,'WAIT_REFUND','测试',NOW());

-- C12 uk_return_prescription：同一处方第二张有效退药单
-- INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at)
-- VALUES ('RT-C12A',1,9120,8120,7,'WAIT_REFUND','测试',NOW());
-- INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at)
-- VALUES ('RT-C12B',1,9120,8120,7,'WAIT_REFUND','测试',NOW());
