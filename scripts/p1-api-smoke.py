# -*- coding: utf-8 -*-
"""P1-A 后端口径与跨域冒烟（仅标准库；会写数据，运行前请用官方init-db重置）。

覆盖：FR-35模拟身份证、FR-36医保卡读卡成功/失败/一次性授权、FR-13倒计时字段、
FR-16模拟位置、FR-19模拟短信、FR-17退费进度/异常报告/人工复核/模拟到账、跨账号隔离。
不接真实外设、短信网关、医保或资金渠道。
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


def ok(result: dict, where: str = "") -> list:
    if result.get("status") != 200:
        raise AssertionError(f"{where}: {result}")
    return result.get("list") or []


def denied(result: dict, status: int, snippet: str, where: str) -> None:
    if result.get("status") != status or snippet not in result.get("msg", ""):
        raise AssertionError(f"{where}: expected {status}/{snippet}, got {result}")


def staff(name: str, password: str) -> str:
    return ok(call("POST", "/staff/auth/login", body={"loginName": name, "password": password}), "staff login")[0]["token"]


def public(name: str, password: str) -> str:
    return ok(call("POST", "/public/auth/login", body={"loginName": name, "password": password}), "public login")[0]["token"]


doctor = staff("doctor01", "Doctor@2026")
cashier = staff("reg01", "Cashier@2026")
root = staff("root", "Root@2026")
pub1 = public("public01", "Patient@2026")
pub2 = public("public02", "Member@2026")

# ---------------------------------------------------------------- FR-35/36 ID and card demo
check(call("POST", "/staff/demo/id-card/read", doctor)["status"] == 403, "医生不能调用收费窗口模拟身份证读卡（401/403角色边界）")
idc = ok(call("POST", "/staff/demo/id-card/read", cashier), "id-card read")[0]
check(idc["demo"] is True and idc["success"] is True and idc["name"] == "林晓岚" and idc["documentType"] == "ID_CARD"
      and idc["documentNo"] == "ID-DEMO-20261228-0001", "收费员成功读取固定虚构身份证数据并填入结构化字段")
check(call("POST", "/staff/demo/medical-card/read", root, {"scenario": "SUCCESS"})["status"] == 403,
      "ROOT不能调用医保卡模拟读卡（业务角色隔离）")

# ---------------------------------------------------------------- FR-13/16/19: public booking, countdown, guide, SMS
created = ok(call("POST", "/public/registrations", pub1, {
    "patientId": 1, "scheduleId": 2, "language": "zh-CN",
    # P1-B FR-14：王建国当日已有种子有效挂号REG-DEMO-0001；本脚本验证确认提示后可继续的原预约主链。
    "confirmDuplicate": True}), "public registration today")[0]
check(created["status"] == "RESERVED" and created["canCancel"] is True
      and created["cancelRuleCode"] == "SAME_DAY_FIVE_MINUTES"
      and 0 < created["cancelRemainingSeconds"] <= 300,
      "当天线上预约返回可退、SAME_DAY_FIVE_MINUTES及0~300秒服务端剩余时间")
future = ok(call("POST", "/public/registrations", pub1, {
    "patientId": 1, "scheduleId": 4, "language": "zh-CN"}), "public registration future")[0]
check(future["canCancel"] is True and future["cancelRuleCode"] == "BEFORE_VISIT_DAY"
      and future["cancelRemainingSeconds"] > 300, "预约日前挂号返回BEFORE_VISIT_DAY及剩余期限")
check(call("GET", f"/public/registrations/{created['id']}", pub2)["status"] == 403, "另一个公众账号不能读取他人的挂号或倒计时")
guide = ok(call("GET", f"/public/registrations/{created['id']}/visit-guide", pub1), "visit guide")[0]
check(guide["demo"] is True and guide["locationAvailable"] is True and guide["buildingZh"] == "门诊楼"
      and guide["floorZh"] == "1层" and guide["roomZh"] == "101诊室" and len(guide["steps"]) == 3
      and guide["departmentNameZh"] == "全科门诊" and guide["doctorNameZh"] == "李医生",
      "位置指引同时返回真实挂号业务节点与固定模拟院区/1层/A区/101诊室路线")
check(call("GET", f"/public/registrations/{created['id']}/visit-guide", pub2)["status"] == 403, "他人不能读取该挂号的模拟位置指引")

notes1 = ok(call("GET", "/public/notifications", pub1), "notifications")
note_types = [n["templateCode"] for n in notes1 if n["registrationId"] == created["id"]]
check("REGISTRATION_SUCCESS" in note_types and "CANCEL_WINDOW" in note_types,
      "预约成功后生成REGISTRATION_SUCCESS与CANCEL_WINDOW模拟短信")
for n in notes1:
    check("13800001111" not in json.dumps(n, ensure_ascii=False), "模拟短信记录不含完整手机号（脱敏）")
    break
check(all(n["provider"] == "DEMO_SMS_GATEWAY" for n in notes1), "短信记录明确来自DEMO_SMS_GATEWAY而非真实运营商")
notes2 = ok(call("GET", "/public/notifications", pub2), "notifications other")
check(all(n["registrationId"] != created["id"] for n in notes2), "账号public02看不到public01的模拟短信")
cancelled = ok(call("POST", f"/public/registrations/{created['id']}/cancel", pub1, {"reason": "P1倒计时内取消"}), "cancel today")[0]
check(cancelled["status"] == "CANCELLED" and cancelled["canCancel"] is False and cancelled["queueVoided"] is True,
      "窗口内退号成功并释放号源，返回不可再退")
notes1_after = ok(call("GET", "/public/notifications", pub1), "notifications after cancel")
check(any(n["registrationId"] == created["id"] and n["templateCode"] == "REGISTRATION_CANCELLED" for n in notes1_after),
      "退号成功后新增REGISTRATION_CANCELLED模拟短信")

# ---------------------------------------------------------------- FR-36: real charge with one-time authorization
ok(call("POST", "/staff/outpatient/registrations/1/accept", doctor), "doctor accepts seed visit")
made = ok(call("POST", "/staff/tech-orders", doctor, {"registrationId": 1, "orders": [{
    "techType": "CHECK", "paymentMethod": "MEDICAL_INSURANCE_CARD_DEMO", "items": [{"techItemId": 2, "quantity": 1}]}]}), "doctor medical order")[0]
check(made["status"] == "WAIT_PAY" and made["selectedPaymentMethod"] == "MEDICAL_INSURANCE_CARD_DEMO",
      "医生开立医技申请可选择医保卡（演示）并记录为待缴费，不实际收款")


def find_waiting(order_id: int) -> dict:
    settlements = ok(call("GET", "/staff/settlements?registrationId=1&status=WAIT_PAY", cashier), "waiting settlements")
    return next(s for s in settlements if s["sourceId"] == order_id and s["sourceType"] == "TECH_ORDER")


first = find_waiting(made["id"])
denied(call("POST", f"/staff/settlements/{first['id']}/pay", cashier, {
    "paymentMethod": "MEDICAL_INSURANCE_CARD_DEMO"}), 400, "模拟读卡", "医保卡无授权收费")
unchanged = ok(call("GET", f"/staff/settlements/{first['id']}", cashier))[0]
check(unchanged["status"] == "WAIT_PAY" and unchanged["paymentMethod"] is None and unchanged["paidAmount"] == 0,
      "无医保卡模拟授权被拒后收费单仍待缴、实际方式为空、0已收")
failed = ok(call("POST", "/staff/demo/medical-card/read", cashier, {"scenario": "FAILURE"}), "medical read failure")[0]
check(failed["demo"] is True and failed["success"] is False and failed["authorizationToken"] is None,
      "医保卡模拟读卡失败：明确success=false且不签发任何授权")
denied(call("POST", f"/staff/settlements/{first['id']}/pay", cashier, {
    "paymentMethod": "MEDICAL_INSURANCE_CARD_DEMO", "demoMedicalCardToken": "forged-token"}), 400, "模拟读卡", "医保卡伪造授权收费")

read1 = ok(call("POST", "/staff/demo/medical-card/read", cashier, {"scenario": "SUCCESS"}), "medical read success")[0]
check(read1["success"] is True and read1["authorizationToken"].startswith("MED-DEMO-") and read1["expiresAt"],
      "医保卡模拟读卡成功：签发一次性短期授权并返回到期时间")
paid1 = ok(call("POST", f"/staff/settlements/{first['id']}/pay", cashier, {
    "paymentMethod": "MEDICAL_INSURANCE_CARD_DEMO", "demoMedicalCardToken": read1["authorizationToken"]}), "pay medical with token")[0]
check(paid1["status"] == "PAID" and paid1["paymentMethod"] == "MEDICAL_INSURANCE_CARD_DEMO"
      and paid1["paidAmount"] == first["receivableAmount"], "持有效模拟授权使用医保卡（演示）收费成功、记为实际支付方式")

# A second medical-card order proves consumed token cannot be reused.
made2 = ok(call("POST", "/staff/tech-orders", doctor, {"registrationId": 1, "orders": [{
    "techType": "LAB", "paymentMethod": "MEDICAL_INSURANCE_CARD_DEMO", "items": [{"techItemId": 3, "quantity": 1}]}]}), "second medical order")[0]
second = find_waiting(made2["id"])
denied(call("POST", f"/staff/settlements/{second['id']}/pay", cashier, {
    "paymentMethod": "MEDICAL_INSURANCE_CARD_DEMO", "demoMedicalCardToken": read1["authorizationToken"]}), 400, "模拟读卡", "已使用授权不得二次收费")
still_waiting = ok(call("GET", f"/staff/settlements/{second['id']}", cashier))[0]
check(still_waiting["status"] == "WAIT_PAY" and still_waiting["paymentMethod"] is None, "重放已用授权不改变第二张收费单状态或金额")

# ---------------------------------------------------------------- FR-17/19: refund progress, notification, exception queue, simulated arrival
refunded1 = ok(call("POST", f"/staff/settlements/{first['id']}/refund", cashier, {
    "reason": "P1模拟退费进度验证", "noticeConfirmed": True}), "first refund")[0]
check(refunded1["status"] == "REFUNDED" and refunded1["paymentMethod"] == "MEDICAL_INSURANCE_CARD_DEMO",
      "医保卡演示收费可按原方式完成模拟退费，收费单记录REFUNDED")
progress1 = ok(call("GET", f"/public/me/settlements/{first['id']}/refund-progress", pub1), "refund progress")[0]
check(progress1["stage"] == "PROCESSING_SIMULATED" and progress1["simulated"] is True
      and progress1["actualFundsMoved"] is False and progress1["withinTwentyFourHours"] is True
      and progress1["remainingSeconds"] > 0 and len(progress1["timeline"]) == 3,
      "已退费立即显示PROCESSING_SIMULATED、24h窗口、剩余秒数、三段轨迹及actualFundsMoved=false")
check(call("GET", f"/public/me/settlements/{first['id']}/refund-progress", pub2)["status"] == 403, "其他公众账号不能查看本人退费进度")
check(call("POST", f"/public/me/settlements/{first['id']}/refund-exceptions", pub2, {"reason": "越权报告"})["status"] == 403,
      "其他公众账号不能对本人收费单报告异常")
denied(call("POST", f"/public/me/settlements/{first['id']}/refund-exceptions", pub1, {"reason": "   "}), 400, "请填写", "退费异常空原因")
reported = ok(call("POST", f"/public/me/settlements/{first['id']}/refund-exceptions", pub1, {"reason": "模拟到账预计时间未到，想人工核对"}), "report refund exception")[0]
check(reported["stage"] == "EXCEPTION_REVIEW" and reported["openException"]["status"] == "OPEN"
      and reported["openException"]["reason"].startswith("模拟到账"), "本人提交异常后进度转EXCEPTION_REVIEW并进入待处理队列")
denied(call("POST", f"/public/me/settlements/{first['id']}/refund-exceptions", pub1, {"reason": "重复"}), 409, "已有", "同一退费不能重复提交未办结异常")
queue = ok(call("GET", "/staff/refund-reviews?status=OPEN", cashier), "review queue")
item = next(x for x in queue if x["settlementId"] == first["id"])
check(item["status"] == "OPEN" and item["patientName"] == "王建国" and item["paymentMethod"] == "MEDICAL_INSURANCE_CARD_DEMO",
      "收费员异常复核队列显示收费单、患者、医保卡演示原实际方式")
denied(call("POST", f"/staff/settlements/{first['id']}/simulate-refund-arrival", cashier), 409, "异常复核", "存在未办结异常时不得直接模拟到账")
denied(call("POST", f"/staff/refund-reviews/{item['id']}/resolve", cashier, {"reviewResult": "BAD", "reviewNote": "x"}), 400, "取值不合法", "异常复核结果枚举校验")
denied(call("POST", f"/staff/refund-reviews/{item['id']}/resolve", cashier, {"reviewResult": "CONFIRMED_ARRIVED", "reviewNote": " "}), 400, "必须填写", "异常复核说明必填")
resolved1 = ok(call("POST", f"/staff/refund-reviews/{item['id']}/resolve", cashier, {
    "reviewResult": "CONFIRMED_ARRIVED", "reviewNote": "模拟渠道轨迹核对完成，确认教学演示到账"}), "resolve confirm arrival")[0]
check(resolved1["status"] == "RESOLVED" and resolved1["reviewResult"] == "CONFIRMED_ARRIVED" and resolved1["reviewNote"],
      "收费员确认模拟到账并办结异常，保存复核结果与说明")
progress1b = ok(call("GET", f"/public/me/settlements/{first['id']}/refund-progress", pub1))[0]
check(progress1b["stage"] == "ARRIVED_SIMULATED" and progress1b["simulatedArrivalAt"] and progress1b["remainingSeconds"] == 0
      and progress1b["actualFundsMoved"] is False and progress1b["openException"] is None,
      "复核确认后进度变为ARRIVED_SIMULATED并记录模拟到账时间，仍非真实资金")
denied(call("POST", f"/staff/settlements/{first['id']}/simulate-refund-arrival", cashier), 409, "已标记", "已模拟到账不得重复标记")
notes_refund = ok(call("GET", "/public/notifications", pub1))
types_refund = [n["templateCode"] for n in notes_refund if n["registrationId"] == 1]
check("REFUND_ACCEPTED" in types_refund and "REFUND_ARRIVED" in types_refund,
      "退费受理与模拟到账分别生成REFUND_ACCEPTED、REFUND_ARRIVED短信")

# Second refund: keep processing resolution closes exception but does not fake arrival.
paid2 = ok(call("POST", "/staff/demo/medical-card/read", cashier, {"scenario": "SUCCESS"}), "read for order 2")[0]
ok(call("POST", f"/staff/settlements/{second['id']}/pay", cashier, {
    "paymentMethod": "MEDICAL_INSURANCE_CARD_DEMO", "demoMedicalCardToken": paid2["authorizationToken"]}), "pay second")
ok(call("POST", f"/staff/settlements/{second['id']}/refund", cashier, {
    "reason": "P1维持处理中分支", "noticeConfirmed": True}), "refund second")
ok(call("POST", f"/public/me/settlements/{second['id']}/refund-exceptions", pub1, {"reason": "仍处理中希望复核"}), "report second")
item2 = next(x for x in ok(call("GET", "/staff/refund-reviews?status=OPEN", cashier)) if x["settlementId"] == second["id"])
resolved2 = ok(call("POST", f"/staff/refund-reviews/{item2['id']}/resolve", cashier, {
    "reviewResult": "KEEP_PROCESSING", "reviewNote": "核对后继续等待模拟处理"}), "resolve keep processing")[0]
check(resolved2["status"] == "RESOLVED" and resolved2["reviewResult"] == "KEEP_PROCESSING", "维持处理中可办结异常且不伪称到账")
progress2 = ok(call("GET", f"/public/me/settlements/{second['id']}/refund-progress", pub1))[0]
check(progress2["stage"] == "PROCESSING_SIMULATED" and progress2["openException"] is None
      and progress2["simulatedArrivalAt"] is None and progress2["remainingSeconds"] > 0,
      "维持处理中后回到PROCESSING_SIMULATED，未写入模拟到账时间")
arrived2 = ok(call("POST", f"/staff/settlements/{second['id']}/simulate-refund-arrival", cashier), "simulate arrival second")[0]
check(arrived2["stage"] == "ARRIVED_SIMULATED" and arrived2["actualFundsMoved"] is False,
      "无异常时收费员可单独标记模拟到账（实际资金仍为false）")

print(f"\nALL {passed} P1-A API/I18N BOUNDARY CHECKS PASSED")
