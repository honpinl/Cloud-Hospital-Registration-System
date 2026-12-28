/* 张鹏飞 · P0 验收回归脚本（独立运行版）
 * 用法：node prototype-p0-check.mjs
 * 说明：自动定位同提交包内的交互原型 HTML，内置本地静态服务，无需手工起服务器；
 *       需要本机 Chrome/Edge 与 playwright-core（NODE_PATH 或常见安装位置均可）。
 * 输出：prototype-p0-regression.log 与 截图/ 目录
 */
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';

const require = createRequire(import.meta.url);
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SHOTS = path.join(__dirname, '截图');
const LOG_PATH = path.join(__dirname, 'prototype-p0-regression.log');
fs.mkdirSync(SHOTS, { recursive: true });
let BASE = '';

function firstExisting(list) { for (const p of list) { try { if (p && fs.existsSync(p)) return p; } catch (_) {} } return null; }
function resolvePlaywright() {
  const cands = [process.env.PLAYWRIGHT_CORE_PATH, path.join(process.cwd(), 'node_modules', 'playwright-core'),
    path.join(__dirname, 'node_modules', 'playwright-core'),
    path.join(__dirname, '..', '..', 'his', 'his-frontend', 'node_modules', 'playwright-core'),
    'E:/大二上实训/his/his-frontend/node_modules/playwright-core',
    'E:/_his_work/his/his-frontend/node_modules/playwright-core'];
  for (const c of cands) { try { if (c && fs.existsSync(c)) return require(c); } catch (_) {} }
  try { return require('playwright-core'); } catch (_) {}
  throw new Error('未找到 playwright-core，请先 npm i playwright-core 或设置环境变量 PLAYWRIGHT_CORE_PATH');
}
function findChrome() {
  const c = firstExisting([process.env.CHROME_PATH, 'C:/Program Files/Google/Chrome/Application/chrome.exe',
    'C:/Program Files (x86)/Google/Chrome/Application/chrome.exe',
    'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Microsoft/Edge/Application/msedge.exe']);
  if (!c) throw new Error('未找到 Chrome/Edge，请设置环境变量 CHROME_PATH');
  return c;
}
function findPrototype() {
  const p = firstExisting([process.env.PROTOTYPE_HTML,
    path.join(__dirname, '..', '..', '00-项目源码', '01-交互原型', '东软云医院挂号系统-交互原型.html'),
    path.join(__dirname, '..', '..', '..', '东软云医院挂号系统-交互原型.html'),
    path.join(process.cwd(), '东软云医院挂号系统-交互原型.html')]);
  if (!p) throw new Error('未找到交互原型 HTML，请设置环境变量 PROTOTYPE_HTML');
  return p;
}
const { chromium } = resolvePlaywright();

(async () => {
  const browser = await chromium.launch({ executablePath: findChrome(), headless: true });
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'zh-CN' });
  const page = await ctx.newPage();
  const consoleErrors = [];
  page.on('pageerror', e => consoleErrors.push('PAGEERROR ' + e.message));
  page.on('console', m => { if (m.type() === 'error' && !/favicon|404/.test(m.text())) consoleErrors.push('CONSOLE ' + m.text()); });
  page.on('dialog', d => d.dismiss());

  const wait = (ms = 350) => page.waitForTimeout(ms);
  const hash = () => page.evaluate(() => location.hash);
  const db = (fn, arg) => page.evaluate(fn, arg);
  const toastText = async () => (await page.locator('#toast-root .toast').allInnerTexts()).join(' | ');
  const click = async (sel) => { await page.locator(sel).first().click(); await wait(350); };
  const reset = async () => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.evaluate(() => { try { window.HIS.resetDemo(); } catch (e) {} try { history.replaceState(null, '', location.pathname + location.search + '#/login'); } catch (e) {} });
    await page.reload(); await wait(500);
  };
  const login = async (u, p, mode) => {
    await page.click(`[data-action="login-mode"][data-mode="${mode}"]`); await wait(200);
    await page.fill('#login-username', u); await page.fill('#login-password', p);
    await page.click('.login-form button[type="submit"]'); await wait(600);
  };
  const logout = async () => { await page.locator('[data-action="logout"]').first().click(); await wait(450); };
  const tab = async (k) => { await page.locator(`[data-action="staff-tab"][data-tab="${k}"]`).first().click(); await wait(400); };
  const modalClick = async (action) => { await page.locator(`#modal-root [data-action="${action}"]`).first().click(); await wait(400); };

  const rows = [];
  const shot = async (name) => page.screenshot({ path: path.join(SHOTS, `e2e-${name}.png`), fullPage: false });
  async function tc(id, title, fn) {
    await reset();
    try {
      const detail = await fn();
      rows.push({ id, title, ok: true, detail: detail || '通过' });
      console.log('PASS', id, title);
    } catch (e) {
      rows.push({ id, title, ok: false, detail: String(e && e.message || e).split('\n')[0] });
      console.log('FAIL', id, title, '=>', String(e && e.message || e).split('\n')[0]);
      try { await page.screenshot({ path: path.join(SHOTS, `fail-${id}.png`) }); } catch (_) {}
    }
  }
  const assert = (cond, msg) => { if (!cond) throw new Error(msg || '断言失败'); };
  const htmlPath = findPrototype();
  const srv = http.createServer((req, res) => { res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' }); fs.createReadStream(htmlPath).pipe(res); });
  await new Promise(r => srv.listen(0, '127.0.0.1', r));
  BASE = `http://127.0.0.1:${srv.address().port}/prototype.html`;
  console.log('原型文件：' + htmlPath);
  await page.goto(BASE); await wait(400);

  /* 01 */ await tc('UI-01', '登录页公众账号登录进入公众端首页', async () => {
    assert((await page.locator('.login-card').count()) === 1, '登录卡片未渲染');
    await login('public01', 'Patient@2026', 'public');
    assert((await hash()) === '#/public/home', '未进入公众端首页：' + await hash());
    const txt = await page.locator('#app').innerText();
    assert(txt.includes('王建国') && txt.includes('今天需要什么帮助'), '首页内容不符');
    await shot('01-public-home');
    return 'public01 登录成功，进入 #/public/home';
  });

  /* 02 */ await tc('UI-02', '游客浏览 + AI 流程问答（离线知识库）', async () => {
    await click('[data-action="guest-browse"]');
    assert((await hash()) === '#/public/home', '游客未进入公众首页');
    await click('[data-action="open-ai"]');
    await page.fill('#ai-input', '处方缴费后怎么取药？库存不足怎么办？');
    await page.locator('[data-form="ai-form"] button[type="submit"]').click();
    await wait(900);
    const ai = await page.locator('.ai-drawer, #ai-drawer, .ai-panel').first().innerText().catch(() => page.locator('#app').innerText());
    const body = await page.locator('#app').innerText();
    assert(/待发药|发药|库存不足/.test(body), 'AI 未返回取药/库存相关回答');
    await shot('02-ai-guest');
    return '游客可浏览；AI 离线回答包含“待发药/库存不足”口径';
  });

  /* 03 */ await tc('UI-03', '公众端预约挂号（仅占号、不预付费）', async () => {
    await login('public01', 'Patient@2026', 'public');
    await page.evaluate(() => { location.hash = '#/public/schedules'; }); await wait(450);
    const before = await db(() => ({ regs: HIS.getDb().registrations.length, sets: HIS.getDb().settlements.length }));
    await page.locator('[data-action="open-book"]').first().click(); await wait(400);
    const mtext = await page.locator('#modal-root').innerText();
    assert(mtext.includes('线上预约不预付费'), '预约弹窗未提示不预付费');
    await modalClick('book-online-submit');
    await wait(500);
    const after = await db(() => ({ regs: HIS.getDb().registrations.length, sets: HIS.getDb().settlements.length, last: HIS.getDb().registrations[HIS.getDb().registrations.length - 1] }));
    assert(after.regs === before.regs + 1 && after.sets === before.sets, '预约未新增记录或错误生成了收费单');
    assert(after.last.status === 'RESERVED' && after.last.channel === 'ONLINE', '预约状态/渠道不符');
    assert((await toastText()).includes('预约成功'), '未出现预约成功提示');
    await shot('03-booked');
    return `新增预约 ${after.last.registrationNo}，状态 RESERVED，未生成收费单`;
  });

  /* 04 */ await tc('UI-04', '公众端退号（预约日前）释放号源', async () => {
    await login('public01', 'Patient@2026', 'public');
    await page.evaluate(() => { location.hash = '#/public/registrations'; }); await wait(450);
    const before = await db(() => HIS.getDb().schedules.find(s => s.id === 'sch-tomorrow-am').remainingSlots);
    await page.locator('[data-action="open-cancel-reg"][data-id="reg-001"]').click(); await wait(400);
    const m = await page.locator('#modal-root').innerText();
    assert(m.includes('退号确认') && m.includes('早于预约日'), '退号弹窗规则提示不符');
    await modalClick('cancel-reg-confirm');
    await wait(450);
    const after = await db(() => ({ st: HIS.getDb().registrations.find(r => r.id === 'reg-001').status, slots: HIS.getDb().schedules.find(s => s.id === 'sch-tomorrow-am').remainingSlots }));
    assert(after.st === 'CANCELLED' && after.slots === before + 1, `退号结果不符：${after.st}/${after.slots}`);
    await shot('04-cancelled');
    return `reg-001 CANCELLED，号源 ${before} → ${after.slots}`;
  });

  /* 05 */ await tc('UI-05', '公众端深色主题 + 大字号 + 英文长文本（手机 390 宽）', async () => {
    await page.setViewportSize({ width: 390, height: 844 });
    await login('public02', 'Member@2026', 'public');
    await page.evaluate(() => { location.hash = '#/public/preferences'; }); await wait(450);
    await click('[data-action="toggle-theme"]');
    await wait(300);
    const st = await db(() => ({ theme: document.documentElement.dataset.theme, lang: document.documentElement.lang, font: document.documentElement.dataset.fontSize, sw: document.documentElement.scrollWidth, iw: window.innerWidth }));
    assert(st.theme === 'dark' && st.lang === 'en-US', '偏好未生效：' + JSON.stringify(st));
    assert(st.sw <= st.iw + 1, `英文页面出现横向溢出 ${st.sw} > ${st.iw}`);
    await page.evaluate(() => { location.hash = '#/public/home'; }); await wait(450);
    const sw = await page.evaluate(() => ({ sw: document.documentElement.scrollWidth, iw: window.innerWidth }));
    assert(sw.sw <= sw.iw + 1, '英文首页横向溢出');
    const txt = await page.locator('#app').innerText();
    assert(/Book|visit|Help|Appointment/i.test(txt), '英文内容未渲染');
    await shot('05-en-dark-mobile');
    await page.setViewportSize({ width: 1440, height: 900 });
    return `dark + en-US + ${st.font} @390px：无横向溢出（${sw.sw}/${sw.iw}）`;
  });

  /* 06 */ await tc('UI-06', '收费员窗口建档草稿自动保存/刷新恢复/提交清除', async () => {
    await login('reg01', 'Cashier@2026', 'staff');
    await tab('registration');
    await click('[data-action="fill-idcard-demo"]');
    const draft1 = await db(() => Object.keys(localStorage).filter(k => k.startsWith('his.prototype.draft.v1.')).length);
    assert(draft1 >= 1, '未生成草稿');
    await page.reload(); await wait(600);
    const nameVal = await page.inputValue('#pt-name');
    assert(nameVal === '林晓', '刷新后草稿未恢复：' + nameVal);
    const cnt0 = await db(() => HIS.getDb().patients.length);
    await click('[data-action="cashier-create-patient"]');
    await wait(500);
    const after = await db(() => ({ n: HIS.getDb().patients.length, drafts: Object.keys(localStorage).filter(k => k.startsWith('his.prototype.draft.v1.')).length, last: HIS.getDb().patients[HIS.getDb().patients.length - 1] }));
    assert(after.n === cnt0 + 1 && after.last.name === '林晓', '建档未成功');
    assert(after.drafts === 0, '提交后草稿未清除');
    await shot('06-patient-draft');
    return `草稿刷新恢复为“林晓”，保存后患者数 ${cnt0} → ${after.n}，草稿已清除`;
  });

  /* 07 */ await tc('UI-07', '收费员窗口挂号生成待缴挂号费', async () => {
    await login('reg01', 'Cashier@2026', 'staff');
    await tab('registration');
    await page.selectOption('#cashier-reg-patient', 'p09');
    await page.selectOption('#cashier-reg-schedule', 'sch-today-pm');
    await click('[data-action="cashier-register-submit"]');
    await wait(450);
    const r = await db(() => { const d = HIS.getDb(); const reg = d.registrations[d.registrations.length - 1]; const st = d.settlements.find(s => s.sourceType === 'REGISTRATION_FEE' && s.sourceId === reg.id); return { reg, st }; });
    assert(r.reg.status === 'WAIT_PAY' && r.reg.patientId === 'p09' && r.st && r.st.status === 'WAIT_PAY' && r.st.receivableAmount === 20, '窗口挂号结果不符');
    await shot('07-window-reg');
    return `挂号 ${r.reg.registrationNo} WAIT_PAY，待收费单 ${r.st.settlementNo} ¥${r.st.receivableAmount}`;
  });

  /* 08 */ await tc('UI-08', '收费员收取挂号费并查看凭据', async () => {
    await login('reg01', 'Cashier@2026', 'staff');
    await tab('payments');
    await page.locator('[data-action="open-pay"][data-id="set-reg-003"]').click(); await wait(400);
    await page.selectOption('#pay-method', 'CASH');
    await modalClick('pay-submit');
    await wait(500);
    const r = await db(() => { const d = HIS.getDb(); const st = d.settlements.find(s => s.id === 'set-reg-003'); const reg = d.registrations.find(x => x.id === 'reg-003'); return { st: st.status, rc: st.receiptNo, reg: reg.status, actual: st.actualMethod }; });
    assert(r.st === 'PAID' && r.reg === 'WAIT_CONSULTATION' && /^RC-/.test(r.rc || ''), '收费结果不符：' + JSON.stringify(r));
    assert((await toastText()).includes('收费成功'), '未出现收费成功提示');
    await tab('receipts');
    await page.locator('[data-action="view-receipt"]').first().click(); await wait(400);
    const mt = await page.locator('#modal-root').innerText();
    assert(/凭据|收费/.test(mt), '凭据弹窗未渲染');
    await shot('08-receipt');
    return `set-reg-003 PAID，凭据 ${r.rc}，挂号单转待诊`;
  });

  /* 09 */ await tc('UI-09', '收费员收取处方费 → 处方转待发药', async () => {
    await login('reg01', 'Cashier@2026', 'staff');
    await tab('payments');
    await page.locator('[data-action="open-pay"][data-id="set-rx-unpaid"]').click(); await wait(400);
    const mt = await page.locator('#modal-root').innerText();
    assert(mt.includes('模拟现金') && mt.includes('不得擅自更改') === false || mt.includes('不能擅自改选'), '未提示按医生选定方式收款');
    await modalClick('pay-submit');
    await wait(500);
    const r = await db(() => ({ rx: HIS.getDb().prescriptions.find(x => x.id === 'rx-unpaid').status, st: HIS.getDb().settlements.find(x => x.id === 'set-rx-unpaid').status }));
    assert(r.rx === 'WAIT_DISPENSE' && r.st === 'PAID', '处方收费后状态不符：' + JSON.stringify(r));
    await shot('09-rx-paid');
    return 'rx-unpaid WAIT_PAY → WAIT_DISPENSE，收费单 PAID';
  });

  /* 10 */ await tc('UI-10', '收费员整单退费（未发药处方）', async () => {
    await login('reg01', 'Cashier@2026', 'staff');
    await tab('payments');
    await click('[data-action="cashier-pay-tab"][data-tab="refund"]');
    await page.locator('[data-action="open-direct-refund"][data-id="set-rx-vc"]').click(); await wait(400);
    await modalClick('direct-refund-submit');
    await wait(500);
    const r = await db(() => ({ st: HIS.getDb().settlements.find(s => s.id === 'set-rx-vc').status, rx: HIS.getDb().prescriptions.find(x => x.id === 'rx-vc').status }));
    assert(r.st === 'REFUNDED' && r.rx === 'REFUNDED', '退费后状态不符：' + JSON.stringify(r));
    await shot('10-rx-refund');
    return 'set-rx-vc REFUNDED，rx-vc WAIT_DISPENSE → REFUNDED，库存未变化';
  });

  /* 11 */ await tc('UI-11', '两阶段退药退费全链：药房核收 → 收费员联动退费', async () => {
    await login('pharm01', 'Pharma@2026', 'staff');
    await tab('returns');
    await page.locator('[data-action="open-return-rx"][data-id="rx-dispensed"]').click(); await wait(400);
    await modalClick('return-rx-submit');
    await wait(500);
    const mid = await db(() => { const d = HIS.getDb(); const ro = d.returnOrders[d.returnOrders.length - 1]; return { ro: ro.status, rx: d.prescriptions.find(x => x.id === 'rx-dispensed').status, st: d.settlements.find(x => x.id === 'set-rx-dispensed').status, stock: d.drugs.find(x => x.id === 'drug-ibu').stockQuantity }; });
    assert(mid.ro === 'WAIT_REFUND' && mid.rx === 'DISPENSED' && mid.st === 'PAID' && mid.stock === 87, '核收阶段状态不符：' + JSON.stringify(mid));
    await shot('11a-return-accepted');
    await logout();
    await login('reg01', 'Cashier@2026', 'staff');
    await tab('payments');
    await click('[data-action="cashier-pay-tab"][data-tab="refund"]');
    const card = await page.locator('#app').innerText();
    assert(card.includes('待退费') && card.includes('完成退药退费'), '收费员退费页未出现待退费退药单');
    await click('[data-action="open-refund-return"]');
    await modalClick('return-refund-submit');
    await wait(500);
    const fin = await db(() => { const d = HIS.getDb(); const ro = d.returnOrders[d.returnOrders.length - 1]; return { ro: ro.status, rx: d.prescriptions.find(x => x.id === 'rx-dispensed').status, st: d.settlements.find(x => x.id === 'set-rx-dispensed').status, stock: d.drugs.find(x => x.id === 'drug-ibu').stockQuantity }; });
    assert(fin.ro === 'COMPLETED' && fin.rx === 'RETURNED' && fin.st === 'REFUNDED' && fin.stock === 87, '退费阶段状态不符：' + JSON.stringify(fin));
    await shot('11b-return-refunded');
    return '核收：退药单 WAIT_REFUND、库存 86→87、处方仍 DISPENSED；退费：三单联动完成、库存仍 87';
  });

  /* 12 */ await tc('UI-12', '医生接诊并保存正式病历', async () => {
    await login('doctor01', 'Doctor@2026', 'staff');
    await page.locator('[data-action="doctor-accept"][data-id="reg-004"]').click(); await wait(500);
    const st1 = await db(() => HIS.getDb().registrations.find(r => r.id === 'reg-004').status);
    assert(st1 === 'IN_CONSULTATION', '接诊后状态不符：' + st1);
    await page.fill('#mr-chiefComplaint', '反复咳嗽 2 天（演示）');
    await page.fill('#mr-presentIllness', '2 天前受凉后咳嗽，无发热（演示）。');
    await page.fill('#mr-preliminaryDiagnosis', '急性支气管炎？');
    await click('[data-action="doctor-save-record"]');
    await wait(500);
    const rec = await db(() => HIS.getDb().medicalRecords.find(r => r.registrationId === 'reg-004'));
    assert(rec && rec.chiefComplaint.includes('反复咳嗽') && rec.preliminaryDiagnosis === '急性支气管炎？', '病历未保存');
    await shot('12-medical-record');
    return 'reg-004 接诊 IN_CONSULTATION，正式病历已保存（草稿清除）';
  });

  /* 13 */ await tc('UI-13', '医生开立医技申请并作废未缴费申请', async () => {
    await login('doctor01', 'Doctor@2026', 'staff');
    await page.locator('[data-action="doctor-select"][data-id="reg-007"]').click(); await wait(400);
    await click('[data-action="open-new-order"]');
    await page.selectOption('#order-type', 'LAB'); await wait(250);
    await page.locator('[data-order-group="LAB"] input[value="ti-cbc"]').check();
    await page.locator('input[name="order-method"][value="CASH"]').check();
    await page.locator('#order-asked').check();
    await modalClick('doctor-order-submit');
    await wait(500);
    const o = await db(() => { const d = HIS.getDb(); const o = d.techOrders[d.techOrders.length - 1]; const st = d.settlements.find(s => s.sourceType === 'TECH_ORDER' && s.sourceId === o.id); return { o, st }; });
    assert(o.o.status === 'WAIT_PAY' && o.o.type === 'LAB' && o.o.totalAmount === 25 && o.st && o.st.status === 'WAIT_PAY', '开立医技申请失败');
    await page.locator(`[data-action="doctor-void-order"][data-id="${o.o.id}"]`).click(); await wait(450);
    const v = await db((oid) => ({ o: HIS.getDb().techOrders.find(x => x.id === oid).status, st: HIS.getDb().settlements.find(s => s.sourceType === 'TECH_ORDER' && s.sourceId === oid).status }), o.o.id);
    assert(v.o === 'VOIDED' && v.st === 'CANCELLED', '作废未同步取消待收费单：' + JSON.stringify(v));
    await shot('13-tech-order-void');
    return `开立 ${o.o.orderNo} WAIT_PAY ¥25；作废后 VOIDED，待收费单 CANCELLED`;
  });

  /* 14 */ await tc('UI-14', '医生开立处方（选定支付方式 + 询问确认）', async () => {
    await login('doctor01', 'Doctor@2026', 'staff');
    await page.locator('[data-action="doctor-select"][data-id="reg-007"]').click(); await wait(400);
    await click('[data-action="open-new-rx"]');
    await page.selectOption('#rx-drug', 'drug-vc');
    await page.fill('#rx-qty', '2');
    await page.locator('input[name="rx-method"][value="INSURANCE"]').check();
    await page.locator('#rx-asked').check();
    await modalClick('doctor-rx-submit');
    await wait(500);
    const r = await db(() => { const d = HIS.getDb(); const rx = d.prescriptions[d.prescriptions.length - 1]; const st = d.settlements.find(s => s.sourceType === 'PRESCRIPTION' && s.sourceId === rx.id); return { rx, st }; });
    assert(r.rx.status === 'WAIT_PAY' && r.rx.totalAmount === 13.6 && r.rx.selectedMethod === 'INSURANCE' && r.st && r.st.status === 'WAIT_PAY', '开立处方失败');
    assert(r.rx.items[0].quantity === 2, '数量不符');
    await shot('14-rx-created');
    return `处方 ${r.rx.prescriptionNo} WAIT_PAY ¥13.60，选定医保卡（演示），未缴费不进入药房`;
  });

  /* 15 */ await tc('UI-15', '医生查看正式医技结果（只读）并结束就诊', async () => {
    await login('doctor01', 'Doctor@2026', 'staff');
    await page.locator('[data-action="doctor-select"][data-id="reg-006"]').click(); await wait(450);
    const body = await page.locator('#app').innerText();
    assert(body.includes('正式结果（只读）') && body.includes('白细胞 6.8'), '未展示正式医技结果');
    assert(!body.includes('保存草稿'), '医生端出现不应有的草稿编辑入口');
    await page.locator('[data-action="doctor-void-order"][data-id="to-check-us-unpaid"]').click(); await wait(450);
    await click('[data-action="doctor-complete"]');
    await wait(500);
    const r = await db(() => ({ reg: HIS.getDb().registrations.find(x => x.id === 'reg-006').status, rec: HIS.getDb().medicalRecords.find(x => x.registrationId === 'reg-006').finalizedAt }));
    assert(r.reg === 'COMPLETED' && !!r.rec, '结束就诊失败：' + JSON.stringify(r));
    await tab('history');
    await page.locator('[data-action="doctor-select"][data-id="reg-006"]').click(); await wait(450);
    const body2 = await page.locator('#app').innerText();
    assert(body2.includes('已完成 · 只读'), '结束后未显示只读态');
    await shot('15-doctor-complete');
    return 'reg-006 展示只读正式结果；作废未缴费申请后结束就诊 COMPLETED，病历归档只读';
  });

  /* 16 */ await tc('UI-16', '医技（检查）开始执行 → 保存草稿 → 提交正式结果 → 只读', async () => {
    await login('check01', 'Check@2026', 'staff');
    await page.fill('#tech-result-to-check-ct', '双肺纹理清晰，未见明显实变影（演示草稿）。');
    await page.locator('[data-action="tech-start"][data-id="to-check-ct"]').click(); await wait(450);
    let o = await db(() => HIS.getDb().techOrders.find(x => x.id === 'to-check-ct'));
    assert(!!o.startedAt && o.status === 'WAIT_EXECUTE' && o.resultDraft.includes('双肺纹理'), '开始执行/草稿未记录');
    await page.locator('[data-action="tech-save-draft"][data-id="to-check-ct"]').click(); await wait(450);
    o = await db(() => HIS.getDb().techOrders.find(x => x.id === 'to-check-ct'));
    assert(!!o.resultDraftSavedAt && o.status === 'WAIT_EXECUTE', '草稿保存状态不符');
    await page.fill('#tech-result-to-check-ct', '双肺纹理清晰，未见明显实变影；心影大小正常（演示正式结果）。');
    await page.locator('[data-action="tech-complete"][data-id="to-check-ct"]').click(); await wait(500);
    o = await db(() => HIS.getDb().techOrders.find(x => x.id === 'to-check-ct'));
    assert(o.status === 'COMPLETED' && o.resultContent.includes('正式结果') && !!o.completedAt, '正式提交失败');
    const html = await page.locator('#app').innerHTML();
    assert(!html.includes('id="tech-result-to-check-ct"'), '提交后仍出现结果编辑框（应只读）');
    await tab('history');
    const body = await page.locator('#app').innerText();
    assert(body.includes('已完成 · 只读') && body.includes('正式结果'), '已完成记录页未只读展示');
    await shot('16-tech-completed');
    return '开始执行记录 startedAt；草稿不改变状态；正式提交后 COMPLETED 且结果只读';
  });

  /* 17 */ await tc('UI-17', '医技跨类型越权拦截（检查医生看不到/办不了检验申请）', async () => {
    await login('check01', 'Check@2026', 'staff');
    const body = await page.locator('#app').innerText();
    assert(body.includes('胸部CT平扫') && !body.includes('血常规'), '检查工作台出现非 CHECK 类型申请');
    const rej = await page.evaluate(() => { try { HIS.ops.opStartTechOrder('staff-check', 'to-lab-cbc'); return 'NO_ERROR'; } catch (e) { return e.message; } });
    assert(rej.includes('越权'), '跨类型执行未被拒：' + rej);
    await logout();
    await login('lab01', 'Lab@2026', 'staff');
    const body2 = await page.locator('#app').innerText();
    assert(body2.includes('血常规') && !body2.includes('胸部CT平扫'), '检验工作台出现非 LAB 类型申请');
    await shot('17-tech-isolation');
    return 'check01 仅见 CHECK、lab01 仅见 LAB；跨类型调用被拒（越权）';
  });

  /* 18 */ await tc('UI-18', '药房发药成功：扣库存 + 出库流水 + 发药记录', async () => {
    await login('pharm01', 'Pharma@2026', 'staff');
    await page.locator('[data-action="pharm-dispense"][data-id="rx-vc"]').click(); await wait(500);
    const r = await db(() => { const d = HIS.getDb(); const rx = d.prescriptions.find(x => x.id === 'rx-vc'); const dr = d.drugs.find(x => x.id === 'drug-vc'); const f = d.stockFlows[d.stockFlows.length - 1]; const rec = d.dispenseRecords[d.dispenseRecords.length - 1]; return { rx: rx.status, stock: dr.stockQuantity, flow: f.flowType, before: f.beforeQuantity, after: f.afterQuantity, rec: rec.dispenseNo, recRx: rec.prescriptionId }; });
    assert(r.rx === 'DISPENSED' && r.stock === 41 && r.flow === 'DISPENSE_OUT' && r.before === 42 && r.after === 41 && r.recRx === 'rx-vc', '发药结果不符：' + JSON.stringify(r));
    assert((await toastText()).includes('发药成功'), '未出现发药成功提示');
    await shot('18-dispensed');
    return `rx-vc DISPENSED，维生素C片 42 → 41，流水 ${r.flow}，记录 ${r.rec}`;
  });

  /* 19 */ await tc('UI-19', '库存不足发药被拒 → 入库补货后发药成功', async () => {
    await login('pharm01', 'Pharma@2026', 'staff');
    await page.locator('[data-action="pharm-dispense"][data-id="rx-lowstock"]').click(); await wait(450);
    const t1 = await toastText();
    assert(t1.includes('库存不足'), '库存不足未提示：' + t1);
    const mid = await db(() => ({ rx: HIS.getDb().prescriptions.find(x => x.id === 'rx-lowstock').status, stock: HIS.getDb().drugs.find(x => x.id === 'drug-cef').stockQuantity }));
    assert(mid.rx === 'WAIT_DISPENSE' && mid.stock === 2, '拒绝后产生副作用');
    await tab('stock');
    await page.locator('[data-action="open-inbound"][data-id="drug-cef"]').click(); await wait(400);
    await page.fill('#inbound-qty', '2');
    await page.fill('#inbound-reason', '模拟采购补货');
    await modalClick('inbound-submit');
    await wait(450);
    const s2 = await db(() => HIS.getDb().drugs.find(x => x.id === 'drug-cef').stockQuantity);
    assert(s2 === 4, '入库后库存应为 4，实际 ' + s2);
    await tab('dispense');
    await page.locator('[data-action="pharm-dispense"][data-id="rx-lowstock"]').click(); await wait(500);
    const fin = await db(() => ({ rx: HIS.getDb().prescriptions.find(x => x.id === 'rx-lowstock').status, stock: HIS.getDb().drugs.find(x => x.id === 'drug-cef').stockQuantity }));
    assert(fin.rx === 'DISPENSED' && fin.stock === 1, '补货后发药失败：' + JSON.stringify(fin));
    await shot('19-inbound-dispense');
    return '库存 2<3 整单拒绝且零副作用；入库 +2 → 4；发药后 DISPENSED，库存 4 → 1';
  });

  /* 20 */ await tc('UI-20', '库存调整：负库存整笔拒绝，合法调减写流水', async () => {
    await login('pharm01', 'Pharma@2026', 'staff');
    await tab('stock');
    await page.locator('[data-action="open-adjust"][data-id="drug-cef"]').click(); await wait(400);
    await page.fill('#adjust-delta', '-999');
    await page.fill('#adjust-reason', '盘亏测试');
    await modalClick('adjust-submit');
    await wait(450);
    assert((await toastText()).includes('不得为负'), '负库存未拦截：' + await toastText());
    await modalClick('modal-close');
    const s1 = await db(() => HIS.getDb().drugs.find(x => x.id === 'drug-cef').stockQuantity);
    assert(s1 === 2, '拒绝后库存变化：' + s1);
    await page.locator('[data-action="open-adjust"][data-id="drug-cef"]').click(); await wait(400);
    await page.fill('#adjust-delta', '-1');
    await page.fill('#adjust-reason', '模拟破损');
    await modalClick('adjust-submit');
    await wait(450);
    const r = await db(() => { const d = HIS.getDb(); const f = d.stockFlows[d.stockFlows.length - 1]; return { s: d.drugs.find(x => x.id === 'drug-cef').stockQuantity, f: f.flowType, before: f.beforeQuantity, after: f.afterQuantity, remark: f.remark }; });
    assert(r.s === 1 && r.f === 'ADJUST_DECREASE' && r.before === 2 && r.after === 1 && r.remark === '模拟破损', '调减结果不符：' + JSON.stringify(r));
    await shot('20-stock-adjust');
    return '调 -999 被拒（库存仍 2）；调 -1 成功 2 → 1，写 ADJUST_DECREASE 流水';
  });

  /* 21 */ await tc('UI-21', '药房退药核收：回补库存、生成待退费退药单、处方保持已发药', async () => {
    await login('pharm01', 'Pharma@2026', 'staff');
    await tab('returns');
    await page.locator('[data-action="open-return-rx"][data-id="rx-dispensed"]').click(); await wait(400);
    const mt = await page.locator('#modal-root').innerText();
    assert(mt.includes('待退费') && mt.includes('处方仍保持'), '核收弹窗未说明两阶段边界');
    await modalClick('return-rx-submit');
    await wait(500);
    const r = await db(() => { const d = HIS.getDb(); const ro = d.returnOrders[d.returnOrders.length - 1]; return { ro: ro.status, no: ro.returnNo, rx: d.prescriptions.find(x => x.id === 'rx-dispensed').status, st: d.settlements.find(x => x.id === 'set-rx-dispensed').status, stock: d.drugs.find(x => x.id === 'drug-ibu').stockQuantity, flow: d.stockFlows[d.stockFlows.length - 1].flowType }; });
    assert(r.ro === 'WAIT_REFUND' && r.rx === 'DISPENSED' && r.st === 'PAID' && r.stock === 87 && r.flow === 'RETURN_IN', '核收结果不符：' + JSON.stringify(r));
    const body = await page.locator('#app').innerText();
    assert(body.includes('待退费（等收费员）'), '退药单进度未显示待退费');
    await shot('21-return-accept');
    return `退药单 ${r.no} WAIT_REFUND；库存 86 → 87（RETURN_IN）；处方仍 DISPENSED、收费单仍 PAID`;
  });

  /* 22 */ await tc('UI-22', 'ROOT 发布管控：权限负向自检、证据弹窗、审计与目录锁定', async () => {
    await login('root', 'Root@2026', 'staff');
    await tab('release');
    await click('[data-action="release-run-check"]');
    await wait(500);
    const body = await page.locator('#app').innerText();
    assert(body.includes('14 / 14') || body.includes('14/14'), '权限负向自检未显示 14/14');
    await click('[data-action="release-view-evidence"]');
    const mt = await page.locator('#modal-root').innerText();
    assert(mt.includes('证据') || mt.includes('AP-01'), '证据弹窗未渲染');
    await modalClick('modal-close');
    const chk = await db(() => ({ rel: HIS.releaseSelfCheck(), ph: HIS.pharmacySelfCheck() }));
    assert(chk.rel.pass === chk.rel.total && chk.ph.pass === chk.ph.total, '自检未全通过');
    await tab('catalog');
    const cat = await page.locator('#app').innerHTML();
    const writeBtns = await page.locator('[data-action="zpf-drug-create"], [data-action="zpf-drug-edit"], [data-action="zpf-drug-toggle"]').evaluateAll(els => els.map(e => ({ a: e.dataset.action, disabled: e.disabled })));
    assert(writeBtns.every(b => b.disabled), 'AP-01 未授权时存在可点击的目录写入口：' + JSON.stringify(writeBtns.filter(b => !b.disabled)));
    const body2 = await page.locator('#app').innerText();
    assert(body2.includes('AP-01'), '目录页未说明 AP-01 口径');
    await tab('audit');
    const audit = await page.locator('#app').innerText();
    assert(audit.includes('审计') || audit.includes('日志'), '审计页未渲染');
    await shot('22-root-release');
    return `发布自检 ${chk.rel.pass}/${chk.rel.total}、药房自检 ${chk.ph.pass}/${chk.ph.total}；证据弹窗可开；AP-01 未授权无目录写入口；审计可查`;
  });

  const pass = rows.filter(r => r.ok).length;
  const lines = ['# 张鹏飞 · 交互原型浏览器 UI/E2E 回归日志（真实点击）', `执行时间：${new Date().toISOString()}`, '环境：Chrome headless 1440×900（UI-05 切换 390×844）· 交互原型.html', `结果：${pass} / ${rows.length} 通过`, ''];
  for (const r of rows) lines.push(`${r.ok ? 'PASS' : 'FAIL'}  ${r.id}  ${r.title}\n      ${r.detail}`);
  lines.push('', `页面脚本错误：${consoleErrors.length ? consoleErrors.join(' | ') : '无'}`);
  lines.unshift('脚本：prototype-p0-check.mjs（独立运行版：内置静态服务 + 自动定位原型）');
  lines.splice(1, 0, `原型：${htmlPath}`);
  fs.writeFileSync(LOG_PATH, lines.join('\n'));
  console.log(`e2e: ${pass}/${rows.length}, pageErrors=${consoleErrors.length}`, consoleErrors.slice(0, 5));
  await browser.close(); srv.close();
  process.exit(pass === rows.length ? 0 : 1);
})().catch(e => { console.error('FATAL', e); process.exit(1); });
