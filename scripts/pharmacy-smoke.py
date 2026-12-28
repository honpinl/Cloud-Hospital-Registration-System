# -*- coding: utf-8 -*-
"""张鹏飞职责范围（药房药库域：FR-32 发药 / FR-33 入库与库存调整 / BR-08 退药核收）接口冒烟测试。

前置：
  1. MySQL 已启动并重置为种子数据（his/init-db.bat 或 schema.sql + data.sql）；
  2. 后端 8080 已启动；
  3. 可选：设置环境变量 HIS_MYSQL 指向 mysql.exe，以执行并发入库与数据库约束检查。

覆盖：
  - 权限：未登录 401；收费员/医生/ROOT 越权 403；药房管理员不能办理退费（403，职责分离）
  - 发药：仅已缴费待发药可发药；库存不足整单拒绝且不扣减；成功扣库存/写流水/生成发药记录；重复发药拒绝
  - 退药核收：仅已发药可核收；原因必填；回补库存、写 RETURN_IN 流水、生成 WAIT_REFUND 退药单；
    处方保持 DISPENSED、收费单保持 PAID；重复核收 409；收费员联动退费后三单完成
  - 入库/调整：正整数、原因必填、调整后库存不得为负、零变动拒绝；流水只追加且 after=before+change
  - 并发：10 并发入库同一药品不丢更新
  - 数据库约束：库存不得为负、流水类型/非零变动/前后余额约束、退药明细数量约束

运行（种子状态）：
  HIS_MYSQL=<mysql.exe> python scripts/pharmacy-smoke.py
"""
import json
import os
import subprocess
import sys
import threading
import urllib.error
import urllib.parse
import urllib.request

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")

BASE = os.environ.get("HIS_BASE", "http://127.0.0.1:8080")
SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))


def _find_mysql():
    env = os.environ.get("HIS_MYSQL")
    if env:
        return env
    candidates = [
        os.path.join(SCRIPT_DIR, "..", "..", "tools", "mysql-8.0.27-winx64", "bin", "mysql.exe"),
        "E:/下载/mysql-9.5.0-winx64/bin/mysql.exe",
        "C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe",
    ]
    for path in candidates:
        if os.path.exists(path):
            return path
    return ""


MYSQL = _find_mysql()
MYSQL_ARGS = ["-h127.0.0.1", "-P3306", "-uroot", "-p123456", "--default-character-set=utf8mb4", "-N", "-B", "his_cloud"]

passed = 0
failed = 0


def call(method, path, body=None, token=None, lang=None):
    path = urllib.parse.quote(path, safe="/?=&%:")
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if lang:
        req.add_header("Accept-Language", lang)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        return {"status": -1, "msg": "HTTP " + str(e.code)}


def check(name, condition, detail=""):
    global passed, failed
    if condition:
        passed += 1
        print("  [PASS] " + name)
    else:
        failed += 1
        print("  [FAIL] " + name + ((" | " + str(detail)) if detail else ""))


def login(login_name, password):
    res = call("POST", "/api/staff/auth/login", {"loginName": login_name, "password": password})
    if res.get("status") != 200 or not res.get("list"):
        raise RuntimeError("login failed for %s: %s" % (login_name, res))
    return res["list"][0]


def mysql_ready():
    return bool(MYSQL) and os.path.exists(MYSQL)


def mysql_run(sql):
    if not mysql_ready():
        return None, "", ""
    proc = subprocess.run([MYSQL] + MYSQL_ARGS + ["-e", sql], capture_output=True, text=True, encoding="utf-8", errors="replace")
    return proc.returncode, (proc.stdout or "").strip(), (proc.stderr or "").strip()


def mysql_scalar(sql):
    rc, out, _ = mysql_run(sql)
    if rc != 0:
        return None
    return out.splitlines()[0] if out else ""


def drugs_of(token):
    res = call("GET", "/api/staff/drugs", token=token)
    return {d["drugCode"]: d for d in (res.get("list") or [])}


def flows_of(token, **params):
    query = "&".join("%s=%s" % (k, urllib.parse.quote(str(v))) for k, v in params.items() if v is not None)
    res = call("GET", "/api/staff/stock-flows" + (("?" + query) if query else ""), token=token)
    return res.get("list") or []


def rx_of(token, status=None, keyword=None):
    params = []
    if status:
        params.append("status=" + urllib.parse.quote(status))
    if keyword:
        params.append("keyword=" + urllib.parse.quote(keyword))
    res = call("GET", "/api/staff/pharmacy/prescriptions" + (("?" + "&".join(params)) if params else ""), token=token)
    return res


def find_rx(token, no):
    res = rx_of(token, keyword=no)
    for item in res.get("list") or []:
        if item["prescriptionNo"] == no:
            return item
    return None


def main():
    pharm = login("pharm01", "Pharma@2026")
    cashier = login("reg01", "Cashier@2026")
    doctor = login("doctor01", "Doctor@2026")
    root = login("root", "Root@2026")
    T = pharm["token"]

    # =================================================================
    print("\n== 1. 权限与职责分离 ==")
    check("未登录访问药房处方列表被拒（401）",
          call("GET", "/api/staff/pharmacy/prescriptions").get("status") == 401)
    check("收费员访问药房处方列表被拒（403）",
          call("GET", "/api/staff/pharmacy/prescriptions", token=cashier["token"]).get("status") == 403)
    check("门诊医生访问药房库存被拒（403）",
          call("GET", "/api/staff/drugs", token=doctor["token"]).get("status") == 403)
    check("ROOT 访问药房库存被拒（403）",
          call("GET", "/api/staff/drugs", token=root["token"]).get("status") == 403)
    check("收费员调用发药接口被拒（403）",
          call("POST", "/api/staff/pharmacy/prescriptions/2/dispense", token=cashier["token"]).get("status") == 403)
    check("药房管理员调用退药退费接口被拒（403，药房不退款）",
          call("POST", "/api/staff/return-orders/1/refund", {"reason": "越权"}, token=T).get("status") == 403)
    check("药房管理员可读取药品目录（200）",
          call("GET", "/api/staff/drugs", token=T).get("status") == 200)

    # =================================================================
    print("\n== 2. 查询与初始种子状态 ==")
    res = rx_of(T, status="WAIT_DISPENSE")
    wait_list = res.get("list") or []
    rx2 = next((x for x in wait_list if x["prescriptionNo"] == "RX-DEMO-0002"), None)
    check("待发药列表仅返回已缴费待发药处方 RX-DEMO-0002 且 canDispense=true",
          res.get("status") == 200 and len(wait_list) == 1 and rx2 is not None and rx2["canDispense"] is True
          and rx2["settlementStatus"] == "PAID" and rx2["items"][0]["currentStock"] == 60, res)
    rx3 = find_rx(T, "RX-DEMO-0003")
    check("已发药处方 RX-DEMO-0003 已有退药单 RO-DEMO-0001（WAIT_REFUND），canReturn=false",
          rx3 is not None and rx3["status"] == "DISPENSED" and rx3["returnNo"] == "RO-DEMO-0001"
          and rx3["returnOrderStatus"] == "WAIT_REFUND" and rx3["canReturn"] is False, rx3)
    rx1 = find_rx(T, "RX-DEMO-0001")
    check("待缴费处方 RX-DEMO-0001 可见但 canDispense=false（未缴费不得发药）",
          rx1 is not None and rx1["status"] == "WAIT_PAY" and rx1["canDispense"] is False, rx1)
    check("非法状态筛选返回 400", rx_of(T, status="NOT_A_STATUS").get("status") == 400)
    check("不存在的处方返回 400",
          call("GET", "/api/staff/pharmacy/prescriptions/99999", token=T).get("status") == 400)
    orders = call("GET", "/api/staff/pharmacy/return-orders?status=WAIT_REFUND", token=T)
    check("退药单列表返回种子退药单 RO-DEMO-0001 且含明细",
          orders.get("status") == 200 and any(o["returnNo"] == "RO-DEMO-0001" and len(o["items"]) == 1 for o in orders["list"]), orders)
    d = drugs_of(T)
    check("药品目录 4 种且库存为种子值 100/80/60/50",
          len(d) == 4 and d["D-AMOX"]["stockQuantity"] == 100 and d["D-IBU"]["stockQuantity"] == 80
          and d["D-GMQL"]["stockQuantity"] == 60 and d["D-VC"]["stockQuantity"] == 50, d)
    seed_flows = flows_of(T)
    check("种子库存流水含 RETURN_IN 49→50（退药回补）",
          any(f["flowType"] == "RETURN_IN" and f["beforeQuantity"] == 49 and f["afterQuantity"] == 50 for f in seed_flows), seed_flows)

    # =================================================================
    print("\n== 3. 发药规则（负向） ==")
    res = call("POST", "/api/staff/pharmacy/prescriptions/1/dispense", token=T)
    check("未缴费处方（RX-DEMO-0001）发药被拒（400）",
          res.get("status") == 400 and "待发药" in res.get("msg", ""), res)
    check("被拒后 RX-DEMO-0001 状态保持 WAIT_PAY 且库存未变",
          find_rx(T, "RX-DEMO-0001")["status"] == "WAIT_PAY" and drugs_of(T)["D-GMQL"]["stockQuantity"] == 60)
    res = call("POST", "/api/staff/pharmacy/prescriptions/3/dispense", token=T)
    check("已发药处方（RX-DEMO-0003）重复发药被拒（400）", res.get("status") == 400, res)
    res = call("POST", "/api/staff/pharmacy/prescriptions/1/dispense", token=T, lang="en-US")
    check("英文提示生效（Accept-Language: en-US）",
          res.get("status") == 400 and "awaiting dispensing" in res.get("msg", ""), res)

    # 库存不足：先调减感冒清热颗粒（drug 3）到 0，再发 RX-DEMO-0002（需 1 盒）
    res = call("POST", "/api/staff/drugs/3/adjust", {"signedQuantityChange": -60, "reason": "测试：临时清零库存"}, token=T)
    check("调减库存至 0 成功（ADJUST_DECREASE -60）", res.get("status") == 200 and res["list"][0]["stockQuantity"] == 0, res)
    res = call("POST", "/api/staff/pharmacy/prescriptions/2/dispense", token=T)
    check("库存不足时发药被拒（400）且提示库存不足",
          res.get("status") == 400 and "库存不足" in res.get("msg", "") and "感冒清热颗粒" in res.get("msg", ""), res)
    rx2_after = find_rx(T, "RX-DEMO-0002")
    d = drugs_of(T)
    check("库存不足被拒后：处方仍 WAIT_DISPENSE、未扣减任何库存（D-AMOX 100 / D-IBU 80 / D-GMQL 0）",
          rx2_after["status"] == "WAIT_DISPENSE" and rx2_after["dispenseRecordId"] is None
          and d["D-AMOX"]["stockQuantity"] == 100 and d["D-IBU"]["stockQuantity"] == 80
          and d["D-GMQL"]["stockQuantity"] == 0, (rx2_after, d))
    check("库存不足被拒后没有生成 DISPENSE_OUT 流水",
          len([f for f in flows_of(T, flowType="DISPENSE_OUT") if f["businessType"] == "DISPENSE_RECORD"]) == 0)
    # 回补库存至 60，准备发药
    res = call("POST", "/api/staff/drugs/3/adjust", {"signedQuantityChange": 60, "reason": "测试：恢复库存"}, token=T)
    check("恢复库存至 60 成功（ADJUST_INCREASE +60）", res.get("status") == 200 and res["list"][0]["stockQuantity"] == 60, res)

    # =================================================================
    print("\n== 4. 发药成功（FR-32） ==")
    res = call("POST", "/api/staff/pharmacy/prescriptions/2/dispense", token=T)
    dispensed = (res.get("list") or [{}])[0]
    check("RX-DEMO-0002 发药成功（200）：DISPENSED、生成发药记录、dispensedAt 有值、canReturn=true",
          res.get("status") == 200 and dispensed.get("status") == "DISPENSED"
          and bool(dispensed.get("dispenseNo")) and bool(dispensed.get("dispensedAt"))
          and dispensed.get("canReturn") is True and dispensed.get("canDispense") is False
          and dispensed.get("pharmacistName") == "孙药师", res)
    check("发药后 D-GMQL 库存 60→59，其余库存不变",
          drugs_of(T)["D-GMQL"]["stockQuantity"] == 59 and drugs_of(T)["D-AMOX"]["stockQuantity"] == 100)
    out_flows = [f for f in flows_of(T, flowType="DISPENSE_OUT") if f["businessType"] == "DISPENSE_RECORD"]
    check("发药流水：DISPENSE_OUT -1，60→59，关联发药记录 ID 与操作人孙药师",
          len(out_flows) == 1 and out_flows[0]["drugId"] == 3 and out_flows[0]["quantityChange"] == -1
          and out_flows[0]["beforeQuantity"] == 60 and out_flows[0]["afterQuantity"] == 59
          and out_flows[0]["businessId"] == dispensed.get("dispenseRecordId")
          and out_flows[0]["operatorName"] == "孙药师" and "RX-DEMO-0002" in (out_flows[0]["remark"] or ""), out_flows)
    res = call("POST", "/api/staff/pharmacy/prescriptions/2/dispense", token=T)
    check("重复发药被拒（400/409）", res.get("status") in (400, 409), res)
    check("重复发药被拒后库存仍为 59、DISPENSE_OUT 流水仍为 1 条",
          drugs_of(T)["D-GMQL"]["stockQuantity"] == 59
          and len([f for f in flows_of(T, flowType="DISPENSE_OUT") if f["businessType"] == "DISPENSE_RECORD"]) == 1)
    logs = call("GET", "/api/staff/pharmacy/prescriptions/2/logs", token=T).get("list") or []
    check("处方留痕含 DISPENSE（WAIT_DISPENSE → DISPENSED）",
          any(l["action"] == "DISPENSE" and l["fromStatus"] == "WAIT_DISPENSE" and l["toStatus"] == "DISPENSED"
              and l["operatorName"] == "孙药师" for l in logs), logs)

    # =================================================================
    print("\n== 5. 退药核收（BR-08 第一阶段）与收费员联动退费 ==")
    res = call("POST", "/api/staff/pharmacy/prescriptions/2/return", {"reason": "   "}, token=T)
    check("退药核收原因为空被拒（400）", res.get("status") == 400 and "原因" in res.get("msg", ""), res)
    res = call("POST", "/api/staff/pharmacy/prescriptions/2/return", {"reason": "x" * 201}, token=T)
    check("退药核收原因超过 200 字被拒（400）", res.get("status") == 400, res)
    res = call("POST", "/api/staff/pharmacy/prescriptions/1/return", {"reason": "未缴费处方"}, token=T)
    check("未发药处方不能退药核收（400）", res.get("status") == 400, res)
    res = call("POST", "/api/staff/pharmacy/prescriptions/3/return", {"reason": "重复核收"}, token=T)
    check("已有待退费退药单的处方重复核收被拒（409）", res.get("status") == 409 and "待退费" in res.get("msg", ""), res)

    res = call("POST", "/api/staff/pharmacy/prescriptions/2/return", {"reason": "患者要求退药（冒烟测试）"}, token=T)
    ro = (res.get("list") or [{}])[0]
    check("RX-DEMO-0002 退药核收成功（200）：生成 WAIT_REFUND 退药单、回补库存、处方仍 DISPENSED",
          res.get("status") == 200 and ro.get("status") == "WAIT_REFUND" and bool(ro.get("returnNo"))
          and ro.get("prescriptionId") == 2 and ro.get("dispenseRecordId") == dispensed.get("dispenseRecordId")
          and ro.get("settlementId") == 6 and ro.get("pharmacistName") == "孙药师"
          and len(ro.get("items") or []) == 1 and ro["items"][0]["drugId"] == 3 and ro["items"][0]["quantity"] == 1
          and ro.get("reason") == "患者要求退药（冒烟测试）", res)
    rx2_after = find_rx(T, "RX-DEMO-0002")
    check("核收后：D-GMQL 库存 59→60；处方仍 DISPENSED；收费单仍 PAID；canReturn=false",
          drugs_of(T)["D-GMQL"]["stockQuantity"] == 60 and rx2_after["status"] == "DISPENSED"
          and rx2_after["settlementStatus"] == "PAID" and rx2_after["canReturn"] is False, rx2_after)
    in_flows = [f for f in flows_of(T, flowType="RETURN_IN") if f["businessType"] == "RETURN_ORDER" and f["businessId"] == ro.get("id")]
    check("退药回补流水：RETURN_IN +1，59→60，关联退药单 ID",
          len(in_flows) == 1 and in_flows[0]["quantityChange"] == 1 and in_flows[0]["beforeQuantity"] == 59
          and in_flows[0]["afterQuantity"] == 60 and "退药核收回补" in (in_flows[0]["remark"] or ""), in_flows)
    res = call("POST", "/api/staff/pharmacy/prescriptions/2/return", {"reason": "重复核收"}, token=T)
    check("同一处方再次核收被拒（409，已有待退费退药单）", res.get("status") == 409, res)
    logs = call("GET", "/api/staff/pharmacy/return-orders/%s/logs" % ro["id"], token=T).get("list") or []
    check("退药单留痕含 ACCEPT（→ WAIT_REFUND，原因与金额）",
          any(l["action"] == "ACCEPT" and l["toStatus"] == "WAIT_REFUND" and l["reason"] == "患者要求退药（冒烟测试）"
              and float(l["amount"] or 0) == 15.0 for l in logs), logs)

    # 收费员第二阶段联动退费：收费单 REFUNDED / 退药单 COMPLETED / 处方 RETURNED
    res = call("POST", "/api/staff/return-orders/%s/refund" % ro["id"], {"reason": "退药退费（冒烟测试）"}, token=cashier["token"])
    st = (res.get("list") or [{}])[0]
    check("收费员凭退药单联动退费成功：收费单 REFUNDED",
          res.get("status") == 200 and st.get("status") == "REFUNDED" and st.get("sourceStatus") == "RETURNED", res)
    rx2_done = find_rx(T, "RX-DEMO-0002")
    ro_done = (call("GET", "/api/staff/pharmacy/return-orders/%s" % ro["id"], token=T).get("list") or [{}])[0]
    check("三单联动完成：处方 RETURNED、退药单 COMPLETED、退款人王芳",
          rx2_done["status"] == "RETURNED" and ro_done.get("status") == "COMPLETED"
          and bool(ro_done.get("refundedAt")) and ro_done.get("refundedByName") == "王芳", (rx2_done, ro_done))
    check("退费后库存保持 60（核收阶段已回补，退费不重复回补）", drugs_of(T)["D-GMQL"]["stockQuantity"] == 60)
    res = call("POST", "/api/staff/pharmacy/prescriptions/2/return", {"reason": "退费后再次核收"}, token=T)
    check("已退药处方再次核收被拒（400）", res.get("status") == 400, res)
    res = call("POST", "/api/staff/return-orders/%s/refund" % ro["id"], {"reason": "重复退费"}, token=cashier["token"])
    check("已完成的退药单不能重复退费（400）", res.get("status") == 400, res)

    # 种子退药单 RO-DEMO-0001（RX-DEMO-0003）由收费员完成退费
    res = call("POST", "/api/staff/return-orders/1/refund", {"reason": "退药退费（种子）"}, token=cashier["token"])
    check("种子退药单 RO-DEMO-0001 联动退费成功（收费单 REFUNDED）",
          res.get("status") == 200 and res["list"][0]["status"] == "REFUNDED", res)
    rx3_done = find_rx(T, "RX-DEMO-0003")
    check("RX-DEMO-0003 变为 RETURNED、D-VC 库存仍为 50",
          rx3_done["status"] == "RETURNED" and drugs_of(T)["D-VC"]["stockQuantity"] == 50, rx3_done)
    completed = call("GET", "/api/staff/pharmacy/return-orders?status=COMPLETED", token=T).get("list") or []
    check("退药单列表 status=COMPLETED 返回 2 张已完成退药单",
          len(completed) == 2 and all(o["status"] == "COMPLETED" for o in completed), completed)

    # =================================================================
    print("\n== 6. 入库与库存调整（FR-33） ==")
    res = call("POST", "/api/staff/drugs/1/inbound", {"quantity": 5, "reason": "采购入库（冒烟测试）"}, token=T)
    check("阿莫西林入库 +5 成功：库存 100→105",
          res.get("status") == 200 and res["list"][0]["stockQuantity"] == 105, res)
    inb = [f for f in flows_of(T, flowType="INBOUND") if f["drugId"] == 1]
    check("入库流水：INBOUND +5，100→105，business_type=DRUG，备注原因，操作人孙药师",
          len(inb) == 1 and inb[0]["quantityChange"] == 5 and inb[0]["beforeQuantity"] == 100
          and inb[0]["afterQuantity"] == 105 and inb[0]["businessType"] == "DRUG" and inb[0]["businessId"] == 1
          and inb[0]["remark"] == "采购入库（冒烟测试）" and inb[0]["operatorName"] == "孙药师", inb)
    for body, label in [({"quantity": 0, "reason": "x"}, "数量 0"),
                        ({"quantity": -3, "reason": "x"}, "负数数量"),
                        ({"quantity": 100000, "reason": "x"}, "超上限数量"),
                        ({"reason": "x"}, "缺少数量"),
                        ({"quantity": 1, "reason": "  "}, "原因为空")]:
        res = call("POST", "/api/staff/drugs/1/inbound", body, token=T)
        check("入库非法参数被拒（400）：%s" % label, res.get("status") == 400, res)
    res = call("POST", "/api/staff/drugs/99999/inbound", {"quantity": 1, "reason": "x"}, token=T)
    check("不存在药品入库被拒（400）", res.get("status") == 400, res)
    check("入库非法请求后库存保持 105", drugs_of(T)["D-AMOX"]["stockQuantity"] == 105)

    res = call("POST", "/api/staff/drugs/1/adjust", {"signedQuantityChange": -5, "reason": "盘亏（冒烟测试）"}, token=T)
    check("库存调减 -5 成功：105→100", res.get("status") == 200 and res["list"][0]["stockQuantity"] == 100, res)
    res = call("POST", "/api/staff/drugs/1/adjust", {"signedQuantityChange": 2, "reason": "盘盈（冒烟测试）"}, token=T)
    check("库存调增 +2 成功：100→102", res.get("status") == 200 and res["list"][0]["stockQuantity"] == 102, res)
    dec = [f for f in flows_of(T, flowType="ADJUST_DECREASE") if f["drugId"] == 1]
    inc = [f for f in flows_of(T, flowType="ADJUST_INCREASE") if f["drugId"] == 1]
    check("调整流水：ADJUST_DECREASE -5（105→100）、ADJUST_INCREASE +2（100→102）",
          len(dec) == 1 and dec[0]["quantityChange"] == -5 and dec[0]["beforeQuantity"] == 105 and dec[0]["afterQuantity"] == 100
          and len(inc) == 1 and inc[0]["quantityChange"] == 2 and inc[0]["beforeQuantity"] == 100 and inc[0]["afterQuantity"] == 102
          and dec[0]["businessType"] == "DRUG" and dec[0]["remark"] == "盘亏（冒烟测试）", (dec, inc))
    dec_count_before = len(flows_of(T, flowType="ADJUST_DECREASE"))
    inc_count_before = len(flows_of(T, flowType="ADJUST_INCREASE"))
    for body, label in [({"signedQuantityChange": 0, "reason": "x"}, "零变动"),
                        ({"signedQuantityChange": -9999, "reason": "调为负数"}, "调为负数"),
                        ({"signedQuantityChange": 1.5, "reason": "x"}, "非整数"),
                        ({"signedQuantityChange": 1, "reason": ""}, "原因为空")]:
        res = call("POST", "/api/staff/drugs/1/adjust", body, token=T)
        check("库存调整非法请求被拒（400）：%s" % label, res.get("status") == 400, res)
    check("调整被拒后库存保持 102 且未新增调整流水",
          drugs_of(T)["D-AMOX"]["stockQuantity"] == 102
          and len(flows_of(T, flowType="ADJUST_DECREASE")) == dec_count_before
          and len(flows_of(T, flowType="ADJUST_INCREASE")) == inc_count_before)
    res = call("POST", "/api/staff/drugs/1/adjust", {"signedQuantityChange": -9999, "reason": "调为负数"}, token=T)
    check("调为负数的提示包含调整后库存为负数说明",
          res.get("status") == 400 and "不得为负" in res.get("msg", ""), res)

    res = call("GET", "/api/staff/stock-flows?flowType=ADJUST_INCREASE", token=T)
    check("流水按类型筛选 ADJUST_INCREASE 只返回调增流水（2 条：恢复库存 +60、盘盈 +2）",
          res.get("status") == 200 and len(res["list"]) == 2 and all(f["flowType"] == "ADJUST_INCREASE" for f in res["list"]), res)
    res = call("GET", "/api/staff/stock-flows?flowType=BAD_TYPE", token=T)
    check("非法流水类型筛选被拒（400）", res.get("status") == 400, res)
    res = call("GET", "/api/staff/drugs?keyword=" + urllib.parse.quote("维生"), token=T)
    check("药品目录关键字检索（维生 → D-VC）",
          res.get("status") == 200 and len(res["list"]) == 1 and res["list"][0]["drugCode"] == "D-VC", res)
    res = call("GET", "/api/staff/stock-flows?keyword=" + urllib.parse.quote("盘盈"), token=T)
    check("流水关键字检索（盘盈）返回调增流水",
          res.get("status") == 200 and len(res["list"]) == 1 and res["list"][0]["remark"] == "盘盈（冒烟测试）", res)

    # =================================================================
    print("\n== 7. 并发入库（10 线程同时入库同一药品） ==")
    before_ibu = drugs_of(T)["D-IBU"]["stockQuantity"]
    errors = []

    def worker():
        try:
            r = call("POST", "/api/staff/drugs/2/inbound", {"quantity": 1, "reason": "并发入库测试"}, token=T)
            if r.get("status") != 200:
                errors.append(r)
        except Exception as e:  # noqa
            errors.append(str(e))

    threads = [threading.Thread(target=worker) for _ in range(10)]
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    after_ibu = drugs_of(T)["D-IBU"]["stockQuantity"]
    check("10 并发入库全部成功、无丢更新（D-IBU %d→%d，流水 10 条）" % (before_ibu, after_ibu),
          not errors and after_ibu == before_ibu + 10
          and len([f for f in flows_of(T, flowType="INBOUND") if f["drugId"] == 2]) == 10, (errors, before_ibu, after_ibu))

    # =================================================================
    print("\n== 8. 数据库约束与审计日志 ==")
    if mysql_ready():
        rc, _, err = mysql_run("UPDATE drug SET stock_quantity = -1 WHERE id = 1;")
        check("数据库 CHECK：库存不得为负（chk_drug_stock 拒绝直接改库）", rc != 0, err)
        rc, _, err = mysql_run("INSERT INTO stock_flow (drug_id, flow_type, quantity_change, before_quantity, after_quantity, business_type, business_id, operator_id, occurred_at) VALUES (1, 'DISPENSE_OUT', -1, 10, 5, 'TEST', 1, 9, NOW());")
        check("数据库 CHECK：流水 after 必须等于 before + change（chk_stock_flow_balance）", rc != 0, err)
        rc, _, err = mysql_run("INSERT INTO stock_flow (drug_id, flow_type, quantity_change, before_quantity, after_quantity, business_type, business_id, operator_id, occurred_at) VALUES (1, 'BAD_FLOW', 1, 10, 11, 'TEST', 1, 9, NOW());")
        check("数据库 CHECK：流水类型白名单（chk_stock_flow_type）", rc != 0, err)
        rc, _, err = mysql_run("INSERT INTO stock_flow (drug_id, flow_type, quantity_change, before_quantity, after_quantity, business_type, business_id, operator_id, occurred_at) VALUES (1, 'ADJUST_INCREASE', 0, 10, 10, 'TEST', 1, 9, NOW());")
        check("数据库 CHECK：流水变动量不得为 0（chk_stock_flow_change）", rc != 0, err)
        rc, _, err = mysql_run("INSERT INTO return_order_item (return_order_id, drug_id, drug_name_snapshot, quantity) VALUES (1, 4, 'x', 0);")
        check("数据库 CHECK：退药明细数量必须大于 0（chk_return_item_quantity）", rc != 0, err)
        bad = mysql_scalar("SELECT COUNT(*) FROM stock_flow WHERE after_quantity <> before_quantity + quantity_change OR after_quantity < 0;")
        check("全部库存流水满足 after = before + change 且非负（异常 0 条）", bad == "0", bad)
        counts = mysql_scalar("SELECT CONCAT(COUNT(*), ':', SUM(action='DISPENSE'), ':', SUM(action='ACCEPT'), ':', SUM(action='RETURN_ACCEPT'), ':', SUM(action='STOCK_INBOUND'), ':', SUM(action='STOCK_ADJUST_INCREASE'), ':', SUM(action='STOCK_ADJUST_DECREASE')) FROM business_log;")
        parts = (counts or "").split(":")
        check("审计日志覆盖 DISPENSE/ACCEPT/RETURN_ACCEPT/STOCK_INBOUND/STOCK_ADJUST_*",
              len(parts) == 7 and int(parts[1]) >= 1 and int(parts[2]) >= 1 and int(parts[3]) >= 1
              and int(parts[4]) >= 2 and int(parts[5]) >= 1 and int(parts[6]) >= 1, counts)
        final = mysql_scalar("SELECT GROUP_CONCAT(CONCAT(drug_code, '=', stock_quantity) ORDER BY id SEPARATOR ',') FROM drug;")
        check("最终库存与流水一致：D-AMOX=102, D-IBU=90, D-GMQL=60, D-VC=50",
              final == "D-AMOX=102,D-IBU=90,D-GMQL=60,D-VC=50", final)
    else:
        print("  [SKIP] 未找到 mysql 客户端（可设置 HIS_MYSQL 后重跑第 8 节）")

    # =================================================================
    print("\n== 9. 药品目录维护（AP-01 已确认归药房管理员） ==")
    flows_before = len(flows_of(T))
    payload = {"drugCode": "D-AP01-TEST", "nameZh": "AP-01 确认测试药", "nameEn": "AP01 Test Drug",
               "spec": "0.1g×10片", "unit": "盒", "unitPrice": 12.5, "enabled": True}
    check("未登录新增药品被拒（401）", call("POST", "/api/staff/drugs", payload).get("status") == 401)
    for role_label, token in [("收费员", cashier["token"]), ("门诊医生", doctor["token"]), ("ROOT", root["token"])]:
        check("%s 新增药品被拒（403）" % role_label,
              call("POST", "/api/staff/drugs", payload, token=token).get("status") == 403)
    res = call("POST", "/api/staff/drugs", payload, token=T)
    check("药房管理员新增药品成功（初始库存 0、启用）",
          res.get("status") == 200 and res.get("list") and res["list"][0]["drugCode"] == "D-AP01-TEST"
          and res["list"][0]["stockQuantity"] == 0 and res["list"][0]["enabled"] is True, res)
    new_id = res["list"][0]["id"] if res.get("list") else None
    check("重复药品编码被拒（400，uk_drug_code）",
          call("POST", "/api/staff/drugs", payload, token=T).get("status") == 400)
    check("中文名为空被拒（400）",
          call("POST", "/api/staff/drugs", dict(payload, drugCode="D-AP01-BAD1", nameZh=""), token=T).get("status") == 400)
    check("负单价被拒（400）",
          call("POST", "/api/staff/drugs", dict(payload, drugCode="D-AP01-BAD2", unitPrice=-1), token=T).get("status") == 400)
    check("超过两位小数单价被拒（400）",
          call("POST", "/api/staff/drugs", dict(payload, drugCode="D-AP01-BAD3", unitPrice=1.234), token=T).get("status") == 400)
    check("ROOT 修改药品目录被拒（403）",
          call("PUT", "/api/staff/drugs/%s" % new_id, payload, token=root["token"]).get("status") == 403)
    upd = {"nameZh": "AP-01 确认测试药（改）", "nameEn": "AP01 Test Drug Updated",
           "spec": "0.2g×20片", "unit": "瓶", "unitPrice": 18.8, "enabled": True}
    res = call("PUT", "/api/staff/drugs/%s" % new_id, upd, token=T)
    check("药房管理员改价/改规格成功且库存仍为 0",
          res.get("status") == 200 and res.get("list") and res["list"][0]["unitPrice"] == 18.8
          and res["list"][0]["stockQuantity"] == 0 and res["list"][0]["spec"] == "0.2g×20片", res)
    check("尝试修改药品编码被拒（400）",
          call("PUT", "/api/staff/drugs/%s" % new_id, dict(upd, drugCode="D-OTHER"), token=T).get("status") == 400)
    check("目录维护不写库存流水（流水总数不变）", len(flows_of(T)) == flows_before)
    check("有库存药品停用被拒（400，D-AMOX 库存 102）",
          call("PUT", "/api/staff/drugs/1", {"nameZh": "阿莫西林胶囊（演示）", "nameEn": "Amoxicillin Capsules (Demo)",
                                             "spec": "0.25g×24粒", "unit": "盒", "unitPrice": 18.6, "enabled": False},
               token=T).get("status") == 400)
    check("有库存药品停用被拒后仍为启用且库存不变",
          drugs_of(T)["D-AMOX"]["enabled"] is True and drugs_of(T)["D-AMOX"]["stockQuantity"] == 102)
    res = call("PUT", "/api/staff/drugs/%s" % new_id, dict(upd, enabled=False), token=T)
    check("零库存新药可停用（400 不应出现）", res.get("status") == 200 and res["list"][0]["enabled"] is False, res)
    res = call("PUT", "/api/staff/drugs/%s" % new_id, dict(upd, enabled=True), token=T)
    check("停用药品可重新启用", res.get("status") == 200 and res["list"][0]["enabled"] is True, res)
    if mysql_ready():
        catalog_logs = mysql_scalar("SELECT COUNT(*) FROM business_log WHERE action IN ('DRUG_CREATE','DRUG_UPDATE','DRUG_DISABLE','DRUG_ENABLE');")
        check("药品目录写入审计留痕齐全（DRUG_CREATE/UPDATE/DISABLE/ENABLE ≥ 4 条）",
              catalog_logs is not None and int(catalog_logs) >= 4, catalog_logs)

    print("\nPharmacy smoke: %d passed, %d failed" % (passed, failed))
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
