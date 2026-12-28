# -*- coding: utf-8 -*-
"""正式 his1 药房并发加强复验（在张鹏飞新版药房正式实现上，50 路并发）。

与 scripts/pharmacy-smoke.py 的第7节10并发入库互补，本脚本检验：
  50 并发发同一处方 / 50 并发核收同一处方 / 50 并发退同一退药单 /
  50 并发入库各+1 / 50 并发调减各-1。
前置：后端默认8080、独立库已重置为当前 his1 的 schema.sql + data.sql 种子、未运行其他改变种子的脚本。
HIS_BASE 可覆盖 http://127.0.0.1:8080。仅使用 Python 标准库；会修改测试库，切勿指向共享库。
运行：python scripts/pharmacy-concurrency-v2.py
"""
from __future__ import annotations

import concurrent.futures
import json
import os
import threading
import urllib.error
import urllib.request

BASE = os.environ.get("HIS_BASE", "http://127.0.0.1:8080").rstrip("/") + "/api"
N = 50
passed = 0


def call(method: str, path: str, token: str | None = None, body: dict | None = None) -> dict:
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json", "Accept-Language": "zh-CN"}
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        return {"status": -error.code, "msg": "HTTP " + str(error.code)}


def check(condition: bool, message: str) -> None:
    global passed
    if not condition:
        raise AssertionError(message)
    passed += 1
    print(f"PASS {passed:02d}: {message}")


def login(username: str, password: str) -> str:
    result = call("POST", "/staff/auth/login", body={"loginName": username, "password": password})
    assert result["status"] == 200, (username, result)
    return result["list"][0]["token"]


def burst(method: str, path: str, token: str, body: dict | None = None) -> list[dict]:
    barrier = threading.Barrier(N)

    def worker(_: int) -> dict:
        barrier.wait(timeout=20)
        return call(method, path, token, body)

    with concurrent.futures.ThreadPoolExecutor(max_workers=N) as pool:
        return list(pool.map(worker, range(N)))


def summarize(results: list[dict]) -> dict[int, int]:
    counts: dict[int, int] = {}
    for item in results:
        status = item.get("status")
        counts[status] = counts.get(status, 0) + 1
    return counts


def drug(token: str, drug_id: int) -> dict:
    result = call("GET", "/staff/drugs", token)
    assert result["status"] == 200, result
    return next(item for item in result["list"] if item["id"] == drug_id)


def flows(token: str, drug_id: int, flow_type: str) -> list[dict]:
    result = call("GET", f"/staff/stock-flows?drugId={drug_id}&flowType={flow_type}&limit=200", token)
    assert result["status"] == 200, result
    return sorted(result["list"], key=lambda item: item["id"])


pharm = login("pharm01", "Pharma@2026")
cashier = login("reg01", "Cashier@2026")
out_before = len(flows(pharm, 3, "DISPENSE_OUT"))
in_before = len(flows(pharm, 3, "RETURN_IN"))

# 1. 50 路并发发同一处方：只能一笔成功。
dispense_results = burst("POST", "/staff/pharmacy/prescriptions/2/dispense", pharm)
counts = summarize(dispense_results)
check(counts.get(200) == 1 and counts.get(-1, 0) == 0 and counts.get(500, 0) == 0
      and sum(counts.values()) == N,
      f"新版发药50并发：成功恰1次、其余业务拒绝、无500/网络异常（{counts}）")
success = next(item for item in dispense_results if item.get("status") == 200)["list"][0]
record_id = success["dispenseRecordId"]
out_after = flows(pharm, 3, "DISPENSE_OUT")
check(bool(success["dispenseNo"]) and success["status"] == "DISPENSED"
      and drug(pharm, 3)["stockQuantity"] == 59 and len(out_after) == out_before + 1
      and out_after[-1]["businessId"] == record_id and out_after[-1]["quantityChange"] == -1
      and (out_after[-1]["beforeQuantity"], out_after[-1]["afterQuantity"]) == (60, 59),
      "新版发药只生成一条发药记录/一条DISPENSE_OUT并只扣库存一次60→59")

# 2. 50 路并发核收同一处方退药：只能生成一张 WAIT_REFUND 退药单。
return_results = burst("POST", "/staff/pharmacy/prescriptions/2/return", pharm,
                       {"reason": "新版50并发退药核收复验"})
counts = summarize(return_results)
check(counts.get(200) == 1 and counts.get(409) == N - 1 and counts.get(-1, 0) == 0
      and counts.get(500, 0) == 0,
      f"新版退药核收50并发：成功恰1次、其余409待退已存在、无500/网络异常（{counts}）")
order = next(item for item in return_results if item.get("status") == 200)["list"][0]
orders = call("GET", "/staff/pharmacy/return-orders?status=WAIT_REFUND", pharm)["list"]
orders_rx2 = [item for item in orders if item["prescriptionId"] == 2]
check(len(orders_rx2) == 1 and orders_rx2[0]["id"] == order["id"] and order["status"] == "WAIT_REFUND"
      and order["reason"] == "新版50并发退药核收复验" and order["dispenseRecordId"] == record_id,
      "新版并发核收后RX2只存在一张WAIT_REFUND退药单，原发药记录/药师/原因可追溯")
in_after = flows(pharm, 3, "RETURN_IN")
check(drug(pharm, 3)["stockQuantity"] == 60 and len(in_after) == in_before + 1
      and in_after[-1]["businessId"] == order["id"] and in_after[-1]["quantityChange"] == 1
      and (in_after[-1]["beforeQuantity"], in_after[-1]["afterQuantity"]) == (59, 60),
      "新版并发核收只回补一次库存59→60，只新增一条RETURN_IN关联该退药单")
rx_after_accept = call("GET", "/staff/pharmacy/prescriptions/2", pharm)["list"][0]
check(rx_after_accept["status"] == "DISPENSED" and rx_after_accept["settlementStatus"] == "PAID"
      and rx_after_accept["canReturn"] is False,
      "新版核收后两阶段隔离：处方仍DISPENSED、收费单仍PAID，不能再次核收")

# 3. 50 路并发由收费员退同一张退药单：只能退一次，药房库存不再变化。
refund_results = burst("POST", f"/staff/return-orders/{order['id']}/refund", cashier,
                       {"reason": "新版50并发退药退费复验"})
counts = summarize(refund_results)
check(counts.get(200) == 1 and counts.get(-1, 0) == 0 and counts.get(500, 0) == 0
      and sum(counts.values()) == N,
      f"新版收费员退药退费50并发：成功恰1次、其余业务拒绝、无500/网络异常（{counts}）")
rx_final = call("GET", "/staff/pharmacy/prescriptions/2", pharm)["list"][0]
check(rx_final["status"] == "RETURNED" and rx_final["settlementStatus"] == "REFUNDED"
      and rx_final["returnOrderStatus"] == "COMPLETED" and rx_final["paidAmount"] == 15.0,
      "新版并发退费三单联动：处方RETURNED、收费单REFUNDED、退药单COMPLETED，实收15.00")
check(drug(pharm, 3)["stockQuantity"] == 60 and len(flows(pharm, 3, "RETURN_IN")) == in_before + 1
      and len(flows(pharm, 3, "DISPENSE_OUT")) == out_before + 1,
      "新版并发退费不再次触碰库存：库存仍60，发药/退回流水均未重复")

# 4. 50 路并发入库同一药品各+1：CAS/行锁防丢失更新。
inbound_mark = "新版并发入库复验"
inbound_results = burst("POST", "/staff/drugs/1/inbound", pharm,
                        {"quantity": 1, "reason": inbound_mark})
counts = summarize(inbound_results)
check(counts.get(200) == N and counts.get(-1, 0) == 0,
      f"新版入库50并发全部成功且无网络/HTTP异常（{counts}）")
inbound_after = flows(pharm, 1, "INBOUND")
new_inbound = [f for f in inbound_after if f["remark"] == inbound_mark]
check(len(new_inbound) == N and drug(pharm, 1)["stockQuantity"] == 150
      and [(f["beforeQuantity"], f["afterQuantity"]) for f in new_inbound]
      == [(100 + i, 101 + i) for i in range(N)],
      "新版入库50并发：D-AMOX 100→150，50条INBOUND流水逐条衔接，无丢失更新/重复")

# 5. 50 路并发盘亏各-1：不出现负库存、不丢更新。
adjust_mark = "新版并发调减复验"
adjust_results = burst("POST", "/staff/drugs/1/adjust", pharm,
                       {"signedQuantityChange": -1, "reason": adjust_mark})
counts = summarize(adjust_results)
check(counts.get(200) == N and counts.get(-1, 0) == 0,
      f"新版调减50并发全部成功且无网络/HTTP异常（{counts}）")
adjust_after = flows(pharm, 1, "ADJUST_DECREASE")
new_adjust = [f for f in adjust_after if f["remark"] == adjust_mark]
check(len(new_adjust) == N and drug(pharm, 1)["stockQuantity"] == 100
      and [(f["beforeQuantity"], f["afterQuantity"]) for f in new_adjust]
      == [(150 - i, 149 - i) for i in range(N)],
      "新版调减50并发：D-AMOX 150→100，50条ADJUST_DECREASE流水逐条衔接且不为负")
check(len(new_inbound) + len(new_adjust) == 100
      and all(f["operatorId"] == 9 for f in new_inbound + new_adjust)
      and all(f["afterQuantity"] == f["beforeQuantity"] + f["quantityChange"] for f in new_inbound + new_adjust),
      "新版并发写入的100条库存流水都有操作药师ID并满足before+change=after")

print(f"\nALL {passed} NEW PHARMACY CONCURRENCY CHECKS PASSED ({N} concurrent requests per phase, 5 phases = {N * 5} requests)")
