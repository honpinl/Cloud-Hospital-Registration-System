# -*- coding: utf-8 -*-
"""范天辰医生域 → 胡开鑫收费域 → 张鹏飞新版正式药房 的真实 HTTP 集成复验。

前置：后端默认8080、独立库已重置为当前 his1 的 schema.sql + data.sql 种子、未运行其他改变种子的脚本。
HIS_BASE 可覆盖。仅使用Python标准库；会修改测试库，切勿指向共享库。
运行：python scripts/doctor-pharmacy-integration.py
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


def login(username: str, password: str) -> tuple[str, dict]:
    result = call("POST", "/staff/auth/login", body={"loginName": username, "password": password})
    assert result["status"] == 200, result
    return result["list"][0]["token"], result["list"][0]


def inventory(token: str) -> dict[int, dict]:
    result = call("GET", "/staff/drugs", token)
    assert result["status"] == 200, result
    return {item["id"]: item for item in result["list"]}


doctor, doctor_user = login("doctor01", "Doctor@2026")
cashier, cashier_user = login("reg01", "Cashier@2026")
pharm, pharm_user = login("pharm01", "Pharma@2026")
check(doctor_user["roleCode"] == "OUTPATIENT_DOCTOR" and cashier_user["roleCode"] == "REGISTRATION_CASHIER"
      and pharm_user["roleCode"] == "PHARMACIST", "医生/收费员/新版药房正式账号登录与角色正确")
accepted = call("POST", "/staff/outpatient/registrations/1/accept", doctor)
check(accepted["status"] == 200 and accepted["list"][0]["status"] == "IN_CONSULTATION",
      "范天辰医生域接诊种子患者，诊次进入IN_CONSULTATION")
enabled = call("GET", "/staff/prescriptions/drugs", doctor)
check(enabled["status"] == 200 and len(enabled["list"]) == 4
      and all(item["enabled"] for item in enabled["list"]),
      "医生开方读取新版基线4种启用药品，DrugVO适配返回正常")
drug = next(item for item in enabled["list"] if item["id"] == 1)
before_inventory = inventory(pharm)

# 医生正式开立第一张处方：D-AMOX*2，线上支付。
created = call("POST", "/staff/prescriptions", doctor, {
    "registrationId": 1,
    "prescriptions": [{"selectedPaymentMethod": "SIMULATED_ONLINE", "items": [{
        "drugId": 1, "quantity": 2, "usageMethod": "口服", "dosage": "每次2粒（整合复验）",
        "frequency": "每日3次", "days": 5}]}],
})
check(created["status"] == 200 and len(created["list"]) == 1, "医生正式开方接口在新基线与新药房层下成功")
rx = created["list"][0]
rx_id = rx["id"]
expected_total = float(drug["unitPrice"]) * 2
check(rx["status"] == "WAIT_PAY" and rx["selectedPaymentMethod"] == "SIMULATED_ONLINE"
      and rx["paymentMethod"] is None and rx["canVoid"] is True
      and float(rx["totalAmount"]) == expected_total and len(rx["items"]) == 1
      and rx["items"][0]["drugNameSnapshot"] == drug["nameZh"] and rx["items"][0]["quantity"] == 2,
      "新版药物目录/处方VO兼容：医生创建返回WAIT_PAY、金额快照正确、支付方式未缴为空、可作废")
doctor_list = call("GET", "/staff/prescriptions?registrationId=1", doctor)
listed = next(item for item in doctor_list["list"] if item["id"] == rx_id)
check(doctor_list["status"] == 200 and listed["status"] == "WAIT_PAY" and listed["canVoid"] is True
      and listed["items"][0]["usageMethod"] == "口服" and float(listed["totalAmount"]) == expected_total,
      "医生处方列表重新查询保留药名/用法/金额与canVoid，新PrescriptionVO同时服务医生工作台")

settlements = call("GET", "/staff/settlements?registrationId=1", cashier)["list"]
rx_settlement = next(item for item in settlements if item["sourceType"] == "PRESCRIPTION" and item["sourceId"] == rx_id)
check(rx_settlement["status"] == "WAIT_PAY" and float(rx_settlement["receivableAmount"]) == expected_total
      and rx_settlement["selectedPaymentMethod"] == "SIMULATED_ONLINE",
      "医生开方同事务生成对应WAIT_PAY收费单且金额/预选支付方式一致")
paid = call("POST", f"/staff/settlements/{rx_settlement['id']}/pay", cashier, {"paymentMethod": "SIMULATED_ONLINE"})
check(paid["status"] == 200 and paid["list"][0]["status"] == "PAID"
      and paid["list"][0]["sourceStatus"] == "WAIT_DISPENSE",
      "收费员收取线上模拟费用，收费单PAID且处方推进WAIT_DISPENSE")
after_pay = next(item for item in call("GET", "/staff/prescriptions?registrationId=1", doctor)["list"] if item["id"] == rx_id)
check(after_pay["status"] == "WAIT_DISPENSE" and after_pay["paymentMethod"] == "SIMULATED_ONLINE"
      and after_pay["canVoid"] is False,
      "医生重新读取：实际支付方式可见、已缴费不可作废，兼容字段由收费单正确回填")

pharmacy_view = call("GET", f"/staff/pharmacy/prescriptions/{rx_id}", pharm)["list"][0]
check(pharmacy_view["status"] == "WAIT_DISPENSE" and pharmacy_view["canDispense"] is True
      and pharmacy_view["canReturn"] is False and pharmacy_view["settlementStatus"] == "PAID"
      and pharmacy_view["items"][0]["drugNameSnapshot"] == drug["nameZh"]
      and pharmacy_view["items"][0]["currentStock"] == before_inventory[1]["stockQuantity"],
      "张鹏飞新版药房即时看到范天辰开立的已缴费处方、快照/当前库存，canDispense=true")

dispensed = call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/dispense", pharm)
rx_after_dispense = dispensed["list"][0]
after_dispense_inventory = inventory(pharm)
check(dispensed["status"] == 200 and rx_after_dispense["status"] == "DISPENSED"
      and rx_after_dispense["canDispense"] is False and rx_after_dispense["canReturn"] is True
      and rx_after_dispense["dispenseRecordId"] is not None and rx_after_dispense["dispenseNo"].startswith("DSP")
      and after_dispense_inventory[1]["stockQuantity"] == before_inventory[1]["stockQuantity"] - 2,
      "新版药师按药房接口发新开处方成功：DISPENSED、发药记录DSP、库存-2、可退标记正确")
flows_out = call("GET", "/staff/stock-flows?drugId=1&flowType=DISPENSE_OUT&limit=200", pharm)["list"]
new_out = [f for f in flows_out if f["remark"].endswith(rx["prescriptionNo"])]
check(len(new_out) == 1 and new_out[0]["businessId"] == rx_after_dispense["dispenseRecordId"]
      and new_out[0]["quantityChange"] == -2 and new_out[0]["afterQuantity"] == before_inventory[1]["stockQuantity"] - 2,
      "新处方发药流水精确关联DSP记录/处方号，库存前后值与数量匹配")

returned = call("POST", f"/staff/pharmacy/prescriptions/{rx_id}/return", pharm,
                 {"reason": "整合复验：医生新开处方退药"})
order = returned["list"][0]
after_accept = call("GET", f"/staff/pharmacy/prescriptions/{rx_id}", pharm)["list"][0]
check(returned["status"] == 200 and order["status"] == "WAIT_REFUND" and order["prescriptionId"] == rx_id
      and order["dispenseRecordId"] == rx_after_dispense["dispenseRecordId"]
      and order["items"][0]["quantity"] == 2 and order["reason"] == "整合复验：医生新开处方退药"
      and after_accept["status"] == "DISPENSED" and after_accept["settlementStatus"] == "PAID"
      and inventory(pharm)[1]["stockQuantity"] == before_inventory[1]["stockQuantity"],
      "新处方核收生成WAIT_REFUND并回补库存，处方/收费单仍DISPENSED/PAID（两阶段隔离）")
refunded = call("POST", f"/staff/return-orders/{order['id']}/refund", cashier, {"reason": "整合复验：退药退款"})
rx_final = call("GET", f"/staff/pharmacy/prescriptions/{rx_id}", pharm)["list"][0]
order_final = call("GET", f"/staff/pharmacy/return-orders/{order['id']}", pharm)["list"][0]
check(refunded["status"] == 200 and refunded["list"][0]["status"] == "REFUNDED"
      and rx_final["status"] == "RETURNED" and rx_final["returnOrderStatus"] == "COMPLETED"
      and rx_final["settlementStatus"] == "REFUNDED" and order_final["status"] == "COMPLETED"
      and order_final["refundedByName"] is not None
      and inventory(pharm)[1]["stockQuantity"] == before_inventory[1]["stockQuantity"],
      "收费员退费完成三单联动：新处方RETURNED/退药单COMPLETED/收费单REFUNDED，退费人不重复动库存")

# 作废：医生未缴费处方 -> VOIDED；收费域同事务取消待收费单。
to_void = call("POST", "/staff/prescriptions", doctor, {
    "registrationId": 1,
    "prescriptions": [{"selectedPaymentMethod": "SIMULATED_CASH", "items": [{
        "drugId": 2, "quantity": 1, "usageMethod": "口服", "dosage": "每次1粒（作废复验）",
        "frequency": "必要时", "days": 1}]}],
})["list"][0]
void_settlement = next(item for item in call("GET", "/staff/settlements?registrationId=1", cashier)["list"]
                       if item["sourceType"] == "PRESCRIPTION" and item["sourceId"] == to_void["id"])
voided = call("POST", f"/staff/prescriptions/{to_void['id']}/void", doctor,
              {"prescriptionId": to_void["id"], "reason": "整合复验：患者取消开方"})
void_view = call("GET", f"/staff/pharmacy/prescriptions/{to_void['id']}", pharm)["list"][0]
void_settle_after = call("GET", f"/staff/settlements/{void_settlement['id']}", cashier)["list"][0]
check(voided["status"] == 200 and voided["list"][0]["status"] == "VOIDED"
      and void_view["status"] == "VOIDED" and void_view["canDispense"] is False and void_view["canReturn"] is False
      and void_settle_after["status"] == "CANCELLED"
      and inventory(pharm)[2]["stockQuantity"] == before_inventory[2]["stockQuantity"],
      "医生作废未缴处方联动收费待单CANCELLED，新药房见VOIDED不可发/退，库存未动")

print(f"\nALL {passed} DOCTOR → CASHIER → PHAMACY-V2 → CASHIER INTEGRATION CHECKS PASSED")
