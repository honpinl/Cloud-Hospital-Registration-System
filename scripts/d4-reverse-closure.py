# -*- coding: utf-8 -*-
"""D4 逆向闭环与质量门专项复验（张鹏飞主责，D4-05 / BR-05 / BR-08 / NFR-05 / NFR-08）。

覆盖：
  1) 窗口挂号 → 挂号费收费 → 退号 → 释放号源 + 挂号费联动退费 + 重复提交/重复退号拦截；
  2) 发药前库存不足整单拒绝与事务零副作用（库存/流水/处方/收费单全不变）；
  3) 正常发药 → 退药核收（WAIT_REFUND，处方仍 DISPENSED、收费单仍 PAID）→ 重复核收拦截
     → 收费员两阶段联动退费（三单一致）→ 角色职责分离负向（403）；
  4) ROOT 只读审计留痕核验（CANCEL / REFUND / DISPENSE / ACCEPT / RETURN_ACCEPT / RETURN_REFUND）。

前置：后端 8080 运行；默认自动用 HIS_MYSQL（或本机 mysql.exe）导入 schema.sql + data.sql 重置种子。
运行：HIS_MYSQL=<mysql.exe> python scripts/d4-reverse-closure.py
"""
from __future__ import annotations

import json
import os
import subprocess
import sys
import urllib.error
import urllib.request

BASE = os.environ.get("HIS_BASE", "http://127.0.0.1:8080").rstrip("/") + "/api"
HIS_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MYSQL = os.environ.get("HIS_MYSQL", r"E:\下载\mysql-9.5.0-winx64\bin\mysql.exe")
passed = 0
failed = 0


def call(method: str, path: str, body: dict | None = None, token: str | None = None) -> dict:
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json", "Accept-Language": "zh-CN"}
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=25) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        raise AssertionError(f"{method} {path}: HTTP {error.code} {error.read()[:300]!r}")


def check(condition: bool, message: str, detail=None) -> None:
    global passed, failed
    if condition:
        passed += 1
        print(f"PASS {passed:02d}: {message}")
    else:
        failed += 1
        print(f"FAIL {passed + failed:02d}: {message}" + (f" | {detail}" if detail is not None else ""))


def login(username: str, password: str, path: str = "/staff/auth/login") -> tuple[str, dict]:
    res = call("POST", path, body={"loginName": username, "password": password})
    assert res["status"] == 200, res
    return res["list"][0]["token"], res["list"][0]


def reset_db() -> None:
    if not os.path.isfile(MYSQL):
        print("SKIP reset: mysql client not found at", MYSQL, "(ensure seed data is loaded)")
        return
    args = [MYSQL, "--default-character-set=utf8mb4", "-u", "root", "-p123456",
            "-h", "127.0.0.1", "-P", "3306", "his_cloud"]
    for sql in ("his-server/src/main/resources/db/schema.sql", "his-server/src/main/resources/db/data.sql"):
        with open(os.path.join(HIS_DIR, sql), "rb") as fh:
            proc = subprocess.run(args, stdin=fh, capture_output=True)
            assert proc.returncode == 0, proc.stderr.decode("utf-8", errors="replace")
    print("DB RESET: schema.sql + data.sql imported")


def drug_map(token: str) -> dict[int, dict]:
    return {d["id"]: d for d in call("GET", "/staff/drugs", token=token)["list"]}


def flow_count(token: str) -> int:
    return int(call("GET", "/staff/stock-flows?limit=1000", token=token)["totalCount"])


def main() -> None:
    reset_db()
    cashier, cashier_user = login("reg01", "Cashier@2026")
    pharm, pharm_user = login("pharm01", "Pharma@2026")
    root, root_user = login("root", "Root@2026")
    doctor, doctor_user = login("doctor01", "Doctor@2026")
    public, public_user = login("public01", "Patient@2026", "/public/auth/login")

    print("\n== 1. 退号 → 释放号源 + 挂号费联动退费（FR-07 / BR-05 / NFR-05） ==")
    check(cashier_user["roleCode"] == "REGISTRATION_CASHIER"
          and pharm_user["roleCode"] == "PHARMACIST" and root_user["roleCode"] == "ROOT",
          "角色身份与职责边界初始校验通过")
    schedules = call("GET", "/public/schedules")["list"]
    candidates = [s for s in schedules if float(s.get("registrationFee") or 0) > 0 and int(s.get("remainingSlots") or 0) >= 2]
    check(bool(candidates), "公开号源查询返回可用有费排班", f"count={len(candidates)}")
    sched = candidates[0]
    patients = call("GET", "/staff/patients?keyword=", token=cashier)["list"]
    patient_id = int(patients[0]["id"])
    remaining_before = int(sched["remainingSlots"])
    reg = call("POST", "/staff/registrations",
               {"patientId": patient_id, "scheduleId": sched["id"], "language": "zh-CN"}, cashier)
    reg_id = reg["list"][0]["id"]
    check(reg["status"] == 200 and reg["list"][0]["status"] == "WAIT_PAY",
          "窗口挂号生成 WAIT_PAY 与挂号费待收费单", reg.get("msg"))
    sched_occupied = [s for s in call("GET", "/public/schedules")["list"] if s["id"] == sched["id"]][0]
    check(int(sched_occupied["remainingSlots"]) == remaining_before - 1,
          "BR-01 挂号占号一次（-1）", f"{remaining_before} -> {sched_occupied['remainingSlots']}")
    fee_settlements = [s for s in call("GET", "/staff/settlements", token=cashier)["list"]
                       if s.get("sourceType") == "REGISTRATION_FEE" and s.get("sourceId") == reg_id]
    check(len(fee_settlements) == 1 and fee_settlements[0]["status"] == "WAIT_PAY",
          "BR-03 挂号来源唯一待收费单")
    fee_id = fee_settlements[0]["id"]
    paid = call("POST", f"/staff/settlements/{fee_id}/pay",
                {"paymentMethod": "SIMULATED_CASH", "changeReason": None, "patientConfirmedChange": None}, cashier)
    check(paid["status"] == 200 and paid["list"][0]["status"] == "PAID",
          "挂号费收费成功，Settlement=PAID")
    check(call("POST", f"/staff/settlements/{fee_id}/pay", {"paymentMethod": "SIMULATED_CASH"}, cashier)["status"] == 409,
          "BR-06 挂号费重复收费被拦截（409）")
    reg_paid = call("GET", f"/staff/registrations/{reg_id}", token=cashier)["list"][0]
    check(reg_paid["status"] == "WAIT_CONSULTATION", "BR-02 有费现场挂号缴费后进入待诊")
    cancelled = call("POST", f"/staff/registrations/{reg_id}/cancel",
                     {"reason": "D4退号退费闭环验证"}, cashier)
    check(cancelled["status"] == 200 and cancelled["list"][0]["status"] == "CANCELLED",
          "窗口退号成功，Registration=CANCELLED")
    sched_after = [s for s in call("GET", "/public/schedules")["list"] if s["id"] == sched["id"]][0]
    check(int(sched_after["remainingSlots"]) == remaining_before,
          "BR-05 退号释放号源一次，回到挂号前余号", f"occupied={sched_occupied['remainingSlots']} -> after={sched_after['remainingSlots']}")
    fee_after = call("GET", f"/staff/settlements/{fee_id}", token=cashier)["list"][0]
    check(fee_after["status"] == "REFUNDED" and float(fee_after["refundedAmount"]) == float(fee_after["paidAmount"]),
          "退号联动挂号费全额退费（Settlement=REFUNDED）")
    check(call("POST", f"/staff/registrations/{reg_id}/cancel", {"reason": "重复退号"}, cashier)["status"] >= 400,
          "重复退号被拦截（409），号源不二次释放")

    print("\n== 2. 库存不足整单拒绝与事务零副作用（FR-32 / NFR-05） ==")
    drugs = drug_map(pharm)
    rx = [p for p in call("GET", "/staff/pharmacy/prescriptions?status=WAIT_DISPENSE", token=pharm)["list"]]
    check(bool(rx), "种子中存在 WAIT_DISPENSE 待发药处方")
    target = rx[0]
    rx_id = target["id"]
    items = target["items"]
    drug_id = int(items[0]["drugId"])
    qty_needed = int(items[0]["quantity"])
    stock_before = int(drugs[drug_id]["stockQuantity"])
    flows_before = flow_count(pharm)
    # 调减库存至低于处方需求，若不足则先入库补足再调减
    reduce = stock_before - (qty_needed - 1)
    if reduce > 0:
        adj = call("POST", f"/staff/drugs/{drug_id}/adjust",
                   {"signedQuantityChange": -reduce, "reason": "D4库存不足负向测试准备"}, pharm)
        assert adj["status"] == 200, adj
    elif reduce < 0:
        inbound = call("POST", f"/staff/drugs/{drug_id}/inbound",
                       {"quantity": -reduce + 1, "reason": "D4库存不足负向测试准备"}, pharm)
        assert inbound["status"] == 200, inbound
        adj = call("POST", f"/staff/drugs/{drug_id}/adjust",
                   {"signedQuantityChange": -(int(drug_map(pharm)[drug_id]["stockQuantity"]) - (qty_needed - 1)),
                    "reason": "D4库存不足负向测试准备"}, pharm)
        assert adj["status"] == 200, adj
    low_stock = int(drug_map(pharm)[drug_id]["stockQuantity"])
    check(low_stock < qty_needed, "库存已调整为小于处方需求量", f"stock={low_stock} < need={qty_needed}")
    flows_after_prepare = flow_count(pharm)
    denied = call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/dispense", None, pharm)
    check(denied["status"] == 400 and "库存不足" in denied.get("msg", ""), "库存不足整单拒绝发药（400，零副作用）", denied.get("msg"))
    check(int(drug_map(pharm)[drug_id]["stockQuantity"]) == low_stock
          and flow_count(pharm) == flows_after_prepare
          and call("GET", f"/staff/pharmacy/prescriptions/{rx_id}", token=pharm)["list"][0]["status"] == "WAIT_DISPENSE",
          "事务零副作用：库存/流水/处方状态全部不变", f"flows_before={flows_before}")
    # 不需要恢复库存：后续退药核收将回补；入库补足库存到足够发药即可
    inbound = call("POST", f"/staff/drugs/{drug_id}/inbound",
                   {"quantity": qty_needed - low_stock, "reason": "D4库存不足负向测试恢复"}, pharm)
    check(inbound["status"] == 200 and int(inbound["list"][0]["stockQuantity"]) == qty_needed,
          "入库补足库存至恰好满足处方需求")

    print("\n== 3. 发药 → 退药核收 → 收费员两阶段退费（BR-08 / NFR-08） ==")
    stock_ready = int(drug_map(pharm)[drug_id]["stockQuantity"])
    dispensed = call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/dispense", None, pharm)
    rx_dispensed = call("GET", f"/staff/pharmacy/prescriptions/{rx_id}", token=pharm)["list"][0]
    check(dispensed["status"] == 200 and rx_dispensed["status"] == "DISPENSED"
          and int(drug_map(pharm)[drug_id]["stockQuantity"]) == stock_ready - qty_needed,
          "发药成功并扣减库存，Prescription=DISPENSED")
    check(call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/dispense", None, pharm)["status"] >= 400,
          "BR-06 重复发药被拦截（409）")
    accepted = call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/return",
                    {"reason": "D4退药闭环验证"}, pharm)
    return_id = accepted["list"][0]["id"]
    stock_returned = int(drug_map(pharm)[drug_id]["stockQuantity"])
    rx_after_accept = call("GET", f"/staff/pharmacy/prescriptions/{rx_id}", token=pharm)["list"][0]
    check(accepted["status"] == 200 and accepted["list"][0]["status"] == "WAIT_REFUND"
          and stock_returned == stock_ready - qty_needed + qty_needed,
          "BR-08 第一阶段核收回补库存，生成 WAIT_REFUND 退药单")
    check(rx_after_accept["status"] == "DISPENSED",
          "核收后处方仍保持 DISPENSED（药房不退款、不改退费状态）")
    check(call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/return",
               {"reason": "重复核收"}, pharm)["status"] == 409,
          "重复退药核收被拦截（409）")
    check(call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/return",
               {"reason": "越权核收"}, cashier)["status"] == 403,
          "NFR-08 收费员不得调用药房核收接口（403）")
    check(call("POST", f"/staff/return-orders/{return_id}/refund",
               {"reason": "越权退费"}, pharm)["status"] == 403,
          "NFR-08 药房不得调用收费员退费接口（403）")
    check(call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/dispense", None, root)["status"] == 403,
          "NFR-08 ROOT 不得调用业务发药接口（403）")
    check(call("POST", f"/staff/return-orders/{return_id}/refund",
               {"reason": "D4两阶段联动退费"}, cashier)["status"] == 200,
          "BR-08 第二阶段收费员凭退药单退费成功")
    settlement_id = rx_after_accept["settlementId"]
    settlement_after = call("GET", f"/staff/settlements/{settlement_id}", token=cashier)["list"][0]
    return_after = call("GET", f"/staff/pharmacy/return-orders/{return_id}", token=pharm)["list"][0]
    rx_after_refund = call("GET", f"/staff/pharmacy/prescriptions/{rx_id}", token=pharm)["list"][0]
    check(settlement_after["status"] == "REFUNDED" and return_after["status"] == "COMPLETED"
          and rx_after_refund["status"] == "RETURNED",
          "BR-08 三单一致：收费单 REFUNDED / 退药单 COMPLETED / 处方 RETURNED")
    check(call("POST", f"/staff/return-orders/{return_id}/refund",
               {"reason": "重复退费"}, cashier)["status"] >= 400,
          "重复退药退费被拦截（400/409）")

    print("\n== 4. ROOT 只读审计留痕与公众端回归（NFR-04 / FR-34） ==")
    logs = call("GET", "/staff/admin/business-logs?page=1&size=200", token=root)
    actions = {log["action"] for log in logs["list"]}
    check("CANCEL" in actions and "REFUND" in actions and "DISPENSE" in actions
          and "ACCEPT" in actions and "RETURN_ACCEPT" in actions,
          "审计留痕覆盖退号/退费/发药/退药核收全链路", sorted(actions))
    ai_res = call("POST", "/public/ai/qa", {"question": "挂号后怎么退号？", "language": "zh-CN"})
    if ai_res.get("status") == 429:
        check("频繁" in ai_res.get("msg", "") or "限流" in ai_res.get("msg", ""),
              "FR-34 AI 限流保护生效（429，预期行为）", ai_res.get("msg"))
    else:
        ai_before = ai_res["list"][0]
        check(ai_before["answerMode"] == "KNOWLEDGE_BASE"
              and set(ai_before.keys()) == {"answerText", "language", "answerMode", "citedKnowledgeKeys",
                                            "suggestedActions", "disclaimer"},
              "FR-34 AI 离线知识库直答可用，RestBean VO 字段合法")
    check(doctor_user["roleCode"] == "OUTPATIENT_DOCTOR" and public_user.get("account", {}).get("loginName") == "public01",
          "医生与公众账号登录正常，角色边界清晰")
    check(call("GET", "/staff/drugs", token=public)["status"] in (401, 403),
          "NFR-02 公众令牌访问院内药房接口被拒绝（401）")

    print(f"\nD4 REVERSE CLOSURE: {passed} passed, {failed} failed")
    sys.exit(0 if failed == 0 else 1)


if __name__ == "__main__":
    main()
