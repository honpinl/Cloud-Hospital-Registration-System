# -*- coding: utf-8 -*-
"""张鹏飞 · 药房药库域 SQL 正查 6 项 + 约束违规 12 项（真实 MySQL 8.0.44）"""
import subprocess, io, os, sys, datetime
MYSQL = r"C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe"
HERE = os.path.dirname(os.path.abspath(__file__))
LOG = os.path.join(HERE, "..", "logs")
os.makedirs(LOG, exist_ok=True)
BASE = [MYSQL, "--protocol=TCP", "-h127.0.0.1", "-P3306", "-uroot", "-p123456", "--default-character-set=utf8mb4", "-D", "his_pharmacy_demo"]

def run_file(f):
    with io.open(os.path.join(HERE, f), "r", encoding="utf-8") as fh:
        p = subprocess.run(BASE, stdin=fh, capture_output=True)
    return p.returncode, p.stdout.decode("utf-8", "replace"), p.stderr.decode("utf-8", "replace")

def run_sql(sql):
    p = subprocess.run(BASE + ["-N", "-B", "-e", sql], capture_output=True)
    return p.returncode, p.stdout.decode("utf-8", "replace").strip(), p.stderr.decode("utf-8", "replace")

out = []
def log(s):
    out.append(s); print(s)

log("# 张鹏飞 · 药房药库域 SQL 实测日志")
log("执行时间：%s" % datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S"))
rc, _, err = run_file("01_schema_pharmacy.sql")
assert rc == 0, err
rc, _, err = run_file("02_seed_pharmacy.sql")
assert rc == 0, err
log("环境：MySQL 8.0.44 / 库 his_pharmacy_demo / utf8mb4 / 脚本 01_schema + 02_seed")
log("")

# ---------- 6 项 SQL 正向核对 ----------
checks = [
    ("Q1", "药品目录 5 种", "SELECT COUNT(*) FROM drug;", "5"),
    ("Q2", "库存合计 314", "SELECT SUM(stock_quantity) FROM drug;", "314"),
    ("Q3", "初始发药记录 1 条", "SELECT COUNT(*) FROM dispense_record;", "1"),
    ("Q4", "初始退药单 0 条（已发药未核收）", "SELECT COUNT(*) FROM return_order;", "0"),
    ("Q5", "无负库存药品", "SELECT COUNT(*) FROM drug WHERE stock_quantity < 0;", "0"),
    ("Q6", "约束总数 12（7 CHECK + 5 UNIQUE）", "SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema='his_pharmacy_demo' AND constraint_type IN ('CHECK','UNIQUE');", "12"),
]
log("## 一、SQL 正向核对（6 项）")
q_pass = 0
for qid, title, sql, exp in checks:
    rc, got, err = run_sql(sql)
    ok = rc == 0 and got == exp
    q_pass += 1 if ok else 0
    log("%s  %s  %s  期望=%s 实际=%s" % ("PASS" if ok else "FAIL", qid, title, exp, got))
log("SQL 正向核对：%d / 6" % q_pass)
log("")

# ---------- 12 项约束违规 ----------
CASES = [
    ("C1", "ck_drug_stock_non_negative", "库存写入 -1", "INSERT INTO drug (drug_code,name_zh,name_en,spec,unit,unit_price,stock_quantity) VALUES ('C-01','测试','Test','1g','盒',1.00,-1);", "ck_drug_stock_non_negative"),
    ("C2", "ck_drug_unit_price_non_negative", "单价写入 -0.01", "INSERT INTO drug (drug_code,name_zh,name_en,spec,unit,unit_price,stock_quantity) VALUES ('C-02','测试','Test','1g','盒',-0.01,0);", "ck_drug_unit_price_non_negative"),
    ("C3", "ck_return_status", "退药单 COMPLETED 但 refunded_at 为空", "INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at,refunded_at) VALUES ('RT-C03',1,9003,8003,7,'COMPLETED','测试',NOW(),NULL);", "ck_return_status"),
    ("C4", "ck_return_item_quantity_positive", "退药明细数量为 0", "INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at) VALUES ('RT-C04',1,9004,8004,7,'WAIT_REFUND','测试',NOW()); INSERT INTO return_order_item (return_order_id,drug_id,drug_name_snapshot,spec_snapshot,quantity) VALUES (LAST_INSERT_ID(),2,'布洛芬缓释胶囊（演示）','0.3g×20粒',0);", "ck_return_item_quantity_positive"),
    ("C5", "ck_stock_flow_type", "非法流水类型 DISPENSE", "INSERT INTO stock_flow (drug_id,flow_type,quantity_change,before_quantity,after_quantity,business_type,operator_id,operator_role,occurred_at) VALUES (2,'DISPENSE',-1,86,85,'DISPENSE_RECORD',7,'PHARMACIST',NOW());", "ck_stock_flow_type"),
    ("C6", "ck_stock_flow_balance", "前后数量不平（86 -1 ≠ 86）", "INSERT INTO stock_flow (drug_id,flow_type,quantity_change,before_quantity,after_quantity,business_type,operator_id,operator_role,occurred_at) VALUES (2,'DISPENSE_OUT',-1,86,86,'DISPENSE_RECORD',7,'PHARMACIST',NOW());", "ck_stock_flow_balance"),
    ("C7", "ck_stock_flow_non_negative", "流水出现负库存（0 → -1）", "INSERT INTO stock_flow (drug_id,flow_type,quantity_change,before_quantity,after_quantity,business_type,operator_id,operator_role,occurred_at) VALUES (2,'ADJUST_DECREASE',-1,0,-1,'STOCK_ADJUST',7,'PHARMACIST',NOW());", "ck_stock_flow_non_negative"),
    ("C8", "uk_drug_code", "药品编码 D-VC 重复", "INSERT INTO drug (drug_code,name_zh,name_en,spec,unit,unit_price,stock_quantity) VALUES ('D-VC','重复编码','Dup','1g','瓶',1.00,0);", "uk_drug_code"),
    ("C9", "uk_dispense_no", "发药单号重复", "INSERT INTO dispense_record (dispense_no,prescription_id,pharmacist_id,dispensed_at) VALUES ('DSP-20261227-0001',9999,7,NOW());", "uk_dispense_no"),
    ("C10", "uk_dispense_prescription", "同一处方第二条发药记录", "INSERT INTO dispense_record (dispense_no,prescription_id,pharmacist_id,dispensed_at) VALUES ('DSP-C10',1003,7,NOW());", "uk_dispense_prescription"),
    ("C11", "uk_return_no", "退药单号重复", "INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at) VALUES ('RT-C11',1,9111,8111,7,'WAIT_REFUND','测试',NOW()); INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at) VALUES ('RT-C11',1,9112,8112,7,'WAIT_REFUND','测试',NOW());", "uk_return_no"),
    ("C12", "uk_return_prescription", "同一处方第二张有效退药单", "INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at) VALUES ('RT-C12A',1,9120,8120,7,'WAIT_REFUND','测试',NOW()); INSERT INTO return_order (return_no,dispense_record_id,prescription_id,settlement_id,pharmacist_id,status,reason,accepted_at) VALUES ('RT-C12B',1,9120,8120,7,'WAIT_REFUND','测试',NOW());", "uk_return_prescription"),
]
log("## 二、约束违规写入拦截（12 项：7 CHECK + 5 UNIQUE）")
c_pass = 0
for cid, cname, desc, sql, key in CASES:
    rc, _, _ = run_file("03_reset_pharmacy.sql")
    assert rc == 0
    rc, out_s, err = run_sql(sql)
    blocked = rc != 0 and (key in err)
    c_pass += 1 if blocked else 0
    first = [l.strip() for l in err.splitlines() if l.strip() and "Warning" not in l]
    log("%s  %s  %s  [%s]  %s" % ("PASS" if blocked else "FAIL", cid, desc, cname, (first[0] if first else "未拦截! rc=%s" % rc)))
log("约束拦截：%d / 12" % c_pass)
log("")
log("总计：SQL 正向 %d/6，约束拦截 %d/12" % (q_pass, c_pass))
io.open(os.path.join(LOG, "sql-constraints-check.log"), "w", encoding="utf-8").write("\n".join(out) + "\n")
sys.exit(0 if q_pass == 6 and c_pass == 12 else 1)
