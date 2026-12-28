# -*- coding: utf-8 -*-
"""NFR-01：50 并发抢最后 1 个号源。
前置：MySQL 已启动并重置为种子数据；后端 8080 已启动（排班 7 余号 = 1）。
运行：python scripts/concurrency-test.py
"""
import concurrent.futures
import json
import threading
import urllib.request

BASE = 'http://127.0.0.1:8080'


def call(method, path, body=None, token=None):
    data = json.dumps(body).encode('utf-8') if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    with urllib.request.urlopen(req, timeout=60) as resp:
        return json.loads(resp.read().decode('utf-8'))


t1 = call('POST', '/api/public/auth/login', {'loginName': 'public01', 'password': 'Patient@2026'})['list'][0]['token']
t2 = call('POST', '/api/public/auth/login', {'loginName': 'public02', 'password': 'Member@2026'})['list'][0]['token']
jobs = [(t1, 1), (t1, 2), (t2, 3)]
barrier = threading.Barrier(50)


def run(i):
    token, patient_id = jobs[i % len(jobs)]
    barrier.wait()
    try:
        return call('POST', '/api/public/registrations', {'patientId': patient_id, 'scheduleId': 7}, token=token)
    except Exception as e:  # noqa
        return {'status': -1, 'msg': str(e)}


with concurrent.futures.ThreadPoolExecutor(max_workers=50) as ex:
    results = list(ex.map(run, range(50)))
success = [r for r in results if r.get('status') == 200]
rejected = [r for r in results if r.get('status') != 200]
http_500 = [r for r in rejected if r.get('status') == 500 or r.get('status') == -1]
print('round1: total=%d success=%d rejected=%d' % (len(results), len(success), len(rejected)))
if success:
    item = success[0]['list'][0]
    print('  success registration:', item['registrationNo'], 'queueNo=', item['queueNo'], 'status=', item['status'])
print('  rejected statuses:', sorted(set(r.get('status') for r in rejected)),
      'sample:', rejected[0].get('msg') if rejected else '')

with concurrent.futures.ThreadPoolExecutor(max_workers=50) as ex:
    results2 = list(ex.map(run, range(50)))
success2 = [r for r in results2 if r.get('status') == 200]
print('round2: total=%d success=%d' % (len(results2), len(success2)))

print('\n期望：round1 success == 1，round2 success == 0，无 HTTP 500/异常；并检查数据库：')
print('  SELECT remaining_slots FROM schedule WHERE id=7;  -- 期望 0')
print('  SELECT COUNT(*) FROM registration WHERE schedule_id=7;  -- 期望 1')
ok = len(success) == 1 and len(success2) == 0 and not http_500
print('RESULT:', 'PASS' if ok else 'FAIL')
raise SystemExit(0 if ok else 1)
