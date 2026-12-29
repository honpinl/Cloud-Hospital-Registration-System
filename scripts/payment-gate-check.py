# -*- coding: utf-8 -*-
"""P1-A支付口径验收：医保卡（演示）已启用但必须成功模拟读卡；失败/缺失/已用授权不得收费。

前置：后端8080、官方his_cloud为当前schema.sql+data.sql种子且未运行其他改变种子的套件。
仅用标准库；会修改测试数据，不要指向共享库。完整P1-A跨域见scripts/p1-api-smoke.py。
运行：python scripts/payment-gate-check.py
"""
from __future__ import annotations

import json
import os
import urllib.error
import urllib.request

BASE = os.environ.get("HIS_BASE", "http://127.0.0.1:8080").rstrip("/") + "/api"
passed = 0


def call(method: str, path: str, token: str | None = None, body: dict | None = None) -> dict:
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json", "Accept-Language": "zh-CN"}
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        raise AssertionError(f"{method} {path}: HTTP {error.code} {error.read()[:300]!r}")


def check(condition: bool, message: str) -> None:
    global passed
    if not condition:
        raise AssertionError(message)
    passed += 1
    print(f"PASS {passed:02d}: {message}")


def login(username: str, password: str) -> str:
    result = call("POST", "/staff/auth/login", body={"loginName": username, "password": password})
    assert result["status"] == 200, result
    return result["list"][0]["token"]


doctor = login("doctor01", "Doctor@2026")
cashier = login("reg01", "Cashier@2026")
accepted = call("POST", "/staff/outpatient/registrations/1/accept", doctor)
assert accepted["status"] == 200 and accepted["list"][0]["status"] == "IN_CONSULTATION"
reserved = "MEDICAL_INSURANCE_CARD_DEMO"


def make_order(item_id: int) -> dict:
    result = call("POST", "/staff/tech-orders", doctor, {"registrationId": 1, "orders": [{
        "techType": "LAB" if item_id == 3 else "CHECK", "paymentMethod": reserved,
        "items": [{"techItemId": item_id, "quantity": 1}]}]})
    assert result["status"] == 200 and result["list"][0]["status"] == "WAIT_PAY", result
    order = result["list"][0]
    settlements = call("GET", "/staff/settlements?registrationId=1&status=WAIT_PAY", cashier)["list"]
    settlement = next(s for s in settlements if s["sourceId"] == order["id"] and s["sourceType"] == "TECH_ORDER")
    return settlement


first = make_order(2)
check(first["selectedPaymentMethod"] == reserved and first["status"] == "WAIT_PAY",
      "医生医技开立可记录医保卡（演示）选择；待缴不收钱")
rejected = call("POST", f"/staff/settlements/{first['id']}/pay", cashier, {"paymentMethod": reserved})
check(rejected["status"] == 400 and "模拟读卡" in rejected["msg"],
      "无模拟读卡授权提交医保卡（演示）实际收费：400拒绝并提示先模拟读卡")
unchanged = call("GET", f"/staff/settlements/{first['id']}", cashier)["list"][0]
check(unchanged["status"] == "WAIT_PAY" and unchanged["paymentMethod"] is None and unchanged["paidAmount"] == 0,
      "无授权被拒后收费单仍待缴、实际支付方式为空、实收0（无副作用）")
failed = call("POST", "/staff/demo/medical-card/read", cashier, {"scenario": "FAILURE"})["list"][0]
check(failed["success"] is False and failed["authorizationToken"] is None,
      "模拟读卡失败明确success=false且不签发授权")
forged = call("POST", f"/staff/settlements/{first['id']}/pay", cashier, {
    "paymentMethod": reserved, "demoMedicalCardToken": "not-a-valid-token"})
check(forged["status"] == 400 and "模拟读卡" in forged["msg"], "伪造授权仍被400拒绝、不收费")

read1 = call("POST", "/staff/demo/medical-card/read", cashier, {"scenario": "SUCCESS"})["list"][0]
check(read1["success"] is True and str(read1["authorizationToken"]).startswith("MED-DEMO-") and read1["expiresAt"],
      "模拟读卡成功才签发一次性、带到期时间的演示授权")
paid = call("POST", f"/staff/settlements/{first['id']}/pay", cashier, {
    "paymentMethod": reserved, "demoMedicalCardToken": read1["authorizationToken"]})
check(paid["status"] == 200 and paid["list"][0]["status"] == "PAID"
      and paid["list"][0]["paymentMethod"] == reserved and paid["list"][0]["receiptNo"],
      "持有效授权可用医保卡（演示）收费成功，实际支付方式/凭据落库")
second = make_order(3)
replayed = call("POST", f"/staff/settlements/{second['id']}/pay", cashier, {
    "paymentMethod": reserved, "demoMedicalCardToken": read1["authorizationToken"]})
check(replayed["status"] == 400 and "模拟读卡" in replayed["msg"],
      "同一模拟读卡授权对第二张收费单重放被400拒绝")
second_state = call("GET", f"/staff/settlements/{second['id']}", cashier)["list"][0]
check(second_state["status"] == "WAIT_PAY" and second_state["paymentMethod"] is None and second_state["paidAmount"] == 0,
      "重放被拒后第二张收费单状态/实际方式/已收金额均未变")
print(f"\nALL {passed} PAYMENT GATE CHECKS PASSED (P1-A)")
