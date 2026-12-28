# -*- coding: utf-8 -*-
"""胡开鑫职责范围 接口冒烟测试。
前置：MySQL 已启动并重置为种子数据（his/init-db.bat）；后端 8080 已启动。
运行：python scripts/api-smoke.py
"""
import json
import urllib.error
import urllib.parse
import urllib.request

BASE = 'http://127.0.0.1:8080'
passed = 0
failed = 0


def call(method, path, body=None, token=None, lang=None):
    path = urllib.parse.quote(path, safe='/?=&%:')
    data = json.dumps(body).encode('utf-8') if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    if lang:
        req.add_header('Accept-Language', lang)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            return json.loads(resp.read().decode('utf-8'))
    except urllib.error.HTTPError as e:
        return {'status': -1, 'msg': 'HTTP ' + str(e.code)}


def check(name, condition, detail=''):
    global passed, failed
    if condition:
        passed += 1
        print('  [PASS]', name, detail)
    else:
        failed += 1
        print('  [FAIL]', name, detail)


print('== 登录与权限 ==')
reg = call('POST', '/api/staff/auth/login', {'loginName': 'reg01', 'password': 'Cashier@2026'})
reg_token = reg['list'][0]['token']
check('挂号收费员登录', reg['status'] == 200 and reg['list'][0]['roleCode'] == 'REGISTRATION_CASHIER')
check('停用账号不能登录',
      call('POST', '/api/staff/auth/login', {'loginName': 'reg_disabled', 'password': 'Cashier@2026'})['status'] == 400)
check('英文错误提示', call('POST', '/api/staff/auth/login', {'loginName': 'reg01', 'password': 'x'}, lang='en-US')['msg'].startswith('Invalid'))
root = call('POST', '/api/staff/auth/login', {'loginName': 'root', 'password': 'Root@2026'})
root_token = root['list'][0]['token']
pub = call('POST', '/api/public/auth/login', {'loginName': 'public01', 'password': 'Patient@2026'})
pub_token = pub['list'][0]['token']
pub2 = call('POST', '/api/public/auth/login', {'loginName': 'public02', 'password': 'Member@2026'})
pub2_token = pub2['list'][0]['token']
check('公众账号登录', pub['status'] == 200 and pub['list'][0]['account']['name'] == '王建国')
check('收费员访问管理接口被拒绝', call('GET', '/api/staff/admin/staff-accounts', token=reg_token)['status'] == 403)
check('root 调用业务接口被拒绝', call('GET', '/api/staff/registrations', token=root_token)['status'] == 403)
check('公众令牌不能访问员工接口', call('GET', '/api/staff/registrations', token=pub_token)['status'] == 401)
check('员工令牌不能访问公众个人接口', call('GET', '/api/public/me/patients', token=reg_token)['status'] == 401)
check('公众账号不能查看他人收费单', call('GET', '/api/public/me/settlements/1', token=pub2_token)['status'] == 403)

print('== 患者建档查档 ==')
p = call('GET', '/api/staff/patients?keyword=张伟', token=reg_token)
check('按姓名查档并脱敏', p['status'] == 200 and p['totalCount'] == 1 and '****' in p['list'][0]['documentNoMasked'])
newp = call('POST', '/api/staff/patients',
            {'name': '冒烟患者', 'documentType': 'ID_CARD', 'documentNo': '510101199901019999',
             'phone': '13612345678', 'gender': 'MALE', 'birthDate': '1999-01-01'}, token=reg_token)
patient_id = newp['list'][0]['id']
check('窗口新建患者档案', newp['status'] == 200 and newp['list'][0]['patientNo'])
check('同一证件重复建档被拒绝',
      call('POST', '/api/staff/patients',
           {'name': '重复', 'documentType': 'ID_CARD', 'documentNo': '510101199901019999'}, token=reg_token)['status'] == 400)

print('== 窗口挂号 -> 缴费 -> 退号联动退费 ==')
r = call('POST', '/api/staff/registrations', {'patientId': patient_id, 'scheduleId': 3}, token=reg_token)
reg1 = r['list'][0]
sid = reg1['settlementId']
check('窗口有费挂号进入 WAIT_PAY 并生成唯一收费单',
      r['status'] == 200 and reg1['status'] == 'WAIT_PAY' and sid is not None)
d = call('GET', '/api/staff/settlements/%s' % sid, token=reg_token)['list'][0]
check('收费前明细分项与总额一致', d['canPay'] and len(d['items']) == 1
      and float(d['items'][0]['amount']) == float(d['receivableAmount']))
pay = call('POST', '/api/staff/settlements/%s/pay' % sid, {'paymentMethod': 'SIMULATED_CASH'}, token=reg_token)
check('收费成功转待诊并生成纸质凭据',
      pay['status'] == 200 and pay['list'][0]['status'] == 'PAID' and pay['list'][0]['sourceStatus'] == 'WAIT_CONSULTATION'
      and pay['list'][0]['receiptNo'])
check('重复收费被拒绝', call('POST', '/api/staff/settlements/%s/pay' % sid, {'paymentMethod': 'SIMULATED_CASH'}, token=reg_token)['status'] == 409)
cancel = call('POST', '/api/staff/registrations/%s/cancel' % reg1['id'], {'reason': '冒烟退号'}, token=reg_token)
check('5 分钟内退号成功且排队号作废', cancel['status'] == 200 and cancel['list'][0]['status'] == 'CANCELLED' and cancel['list'][0]['queueVoided'])
after = call('GET', '/api/staff/settlements/%s' % sid, token=reg_token)['list'][0]
check('退号联动原收费单退费', after['status'] == 'REFUNDED' and float(after['refundedAmount']) == 15.0)

print('== 线上预约不预付 -> 到院现场缴费 ==')
online = call('POST', '/api/public/registrations', {'patientId': 3, 'scheduleId': 4}, token=pub2_token, lang='en-US')
o = online['list'][0]
check('线上预约只占号、不生成应付款', online['status'] == 200 and o['status'] == 'RESERVED' and o['settlementId'] is None)
arrive = call('POST', '/api/staff/registrations/%s/arrive' % o['id'], {'paymentMethod': 'SIMULATED_ONLINE'}, token=reg_token)
check('到院现场缴费后进入待诊', arrive['status'] == 200 and arrive['list'][0]['status'] == 'WAIT_CONSULTATION'
      and arrive['list'][0]['settlementStatus'] == 'PAID')

print('== 医技/处方收费与退费规则 ==')
check('收费员不能静默改选医生已选方式',
      call('POST', '/api/staff/settlements/2/pay', {'paymentMethod': 'SIMULATED_CASH'}, token=reg_token)['status'] == 400)
changed = call('POST', '/api/staff/settlements/2/pay',
               {'paymentMethod': 'SIMULATED_CASH', 'patientConfirmedChange': True, 'changeReason': '患者要求改为现金'}, token=reg_token)
check('确认改选并留痕后可收费', changed['status'] == 200 and changed['list'][0]['sourceStatus'] == 'WAIT_EXECUTE'
      and changed['list'][0]['paymentMethodChangedReason'] == '患者要求改为现金')
check('改选后保留医生原选定方式、实际方式单独记录',
      changed['list'][0]['selectedPaymentMethod'] == 'SIMULATED_ONLINE'
      and changed['list'][0]['paymentMethod'] == 'SIMULATED_CASH')
check('未缴费但来源未作废的收费单不能取消',
      call('POST', '/api/staff/settlements/5/cancel', {'reason': '冒烟'}, token=reg_token)['status'] == 400)
check('已收费的收费单不能取消，只能退费',
      call('POST', '/api/staff/settlements/1/cancel', {'reason': '冒烟'}, token=reg_token)['status'] == 409)
check('未执行医技未完成告知不得退费',
      call('POST', '/api/staff/settlements/3/refund', {'reason': '不做了'}, token=reg_token)['status'] == 400)
refunded = call('POST', '/api/staff/settlements/3/refund', {'reason': '不做了', 'noticeConfirmed': True}, token=reg_token)
check('告知确认后退费成功', refunded['status'] == 200 and refunded['list'][0]['status'] == 'REFUNDED'
      and refunded['list'][0]['sourceStatus'] == 'REFUNDED')
check('已开始执行的医技不能退费',
      call('POST', '/api/staff/settlements/4/refund', {'reason': '不做了', 'noticeConfirmed': True}, token=reg_token)['status'] == 400)
check('未发药处方整单退费成功',
      call('POST', '/api/staff/settlements/6/refund', {'reason': '患者不要了'}, token=reg_token)['status'] == 200)
check('已发药处方不能直接退费',
      call('POST', '/api/staff/settlements/7/refund', {'reason': '退货'}, token=reg_token)['status'] == 400)
ro = call('POST', '/api/staff/return-orders/1/refund', {'reason': '患者退药'}, token=reg_token)
check('凭退药单联动退费：收费单/退药单/处方三单一致',
      ro['status'] == 200 and ro['list'][0]['status'] == 'REFUNDED' and ro['list'][0]['sourceStatus'] == 'RETURNED')

print('== 凭据、账号、偏好 ==')
mail = call('POST', '/api/staff/settlements/1/receipt/email', {'email': 'test@example.com'}, token=reg_token)
check('电子版凭据模拟发送', mail['status'] == 200 and mail['list'][0]['sendStatus'] == 'SIMULATED_SENT'
      and mail['list'][0]['recipientEmailMasked'] == 'te***@example.com')
pref = call('PUT', '/api/public/me/preferences', {'language': 'en-US', 'theme': 'dark', 'fontSize': 'large', 'elderlyMode': True}, token=pub_token)
check('展示偏好保存到账号', pref['status'] == 200 and pref['list'][0]['theme'] == 'dark' and pref['list'][0]['elderlyMode'] is True)
newstaff = call('POST', '/api/staff/admin/staff-accounts',
                {'loginName': 'reg_smoke', 'nameZh': '冒烟收费员', 'nameEn': 'Smoke Cashier', 'roleId': 2,
                 'departmentId': 8, 'password': 'NewPass@2026'}, token=root_token)
check('ROOT 新建员工账号', newstaff['status'] == 200)
logs = call('GET', '/api/staff/admin/business-logs?size=5', token=root_token)
check('审计日志可查询', logs['status'] == 200 and logs['totalCount'] > 0)

print('\nAPI smoke: %d passed, %d failed' % (passed, failed))
raise SystemExit(1 if failed else 0)
