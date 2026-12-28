/* 张鹏飞 · 全组多端回归矩阵：视口 × 主题 × 字号 × 语言 × 老年模式 × 角色页面
   检查：横向溢出、文本裁切（非省略号）、页面脚本错误，并输出抽样截图 */
const { chromium } = require('playwright-core');
const fs = require('fs'); const path = require('path');
const SHOTS = path.join(__dirname, '..', 'shots'); const LOGS = path.join(__dirname, '..', 'logs');
fs.mkdirSync(SHOTS, { recursive: true }); fs.mkdirSync(LOGS, { recursive: true });
const BASE = 'http://127.0.0.1:8765/' + encodeURIComponent('东软云医院挂号系统-交互原型.html');
const VIEWPORTS = [{ w: 360, h: 800, n: '360-手机小屏' }, { w: 390, h: 844, n: '390-手机' }, { w: 768, h: 1024, n: '768-平板' }, { w: 1440, h: 900, n: '1440-PC' }];
const PUBLIC_PAGES = ['home', 'schedules', 'registrations', 'patients', 'fees', 'notifications', 'preferences'];
const STAFF = {
  ROOT: ['overview', 'accounts', 'roles', 'master', 'audit', 'release', 'catalog'],
  REGISTRATION_CASHIER: ['registration', 'payments', 'receipts', 'schedules'],
  OUTPATIENT_DOCTOR: ['workbench', 'history'],
  CHECK_DOCTOR: ['work', 'history'], LAB_DOCTOR: ['work', 'history'], TREATMENT_DOCTOR: ['work', 'history'],
  PHARMACIST: ['dispense', 'returns', 'stock', 'flows', 'control', 'catalog']
};
const CREDS = { ROOT: ['root', 'Root@2026'], REGISTRATION_CASHIER: ['reg01', 'Cashier@2026'], OUTPATIENT_DOCTOR: ['doctor01', 'Doctor@2026'], CHECK_DOCTOR: ['check01', 'Check@2026'], LAB_DOCTOR: ['lab01', 'Lab@2026'], TREATMENT_DOCTOR: ['treat01', 'Treat@2026'], PHARMACIST: ['pharm01', 'Pharma@2026'] };

const CHECK_JS = () => {
  const out = { sw: document.documentElement.scrollWidth, iw: window.innerWidth, clipped: [], offscreen: [] };
  const els = document.querySelectorAll('#app *, #toast-root *, #modal-root *');
  for (const el of els) {
    const cs = getComputedStyle(el); const r = el.getBoundingClientRect();
    if (r.width < 2 || r.height < 2 || cs.visibility === 'hidden' || cs.display === 'none') continue;
    const hasText = [...el.childNodes].some(n => n.nodeType === 3 && n.textContent.trim().length > 1);
    if (!hasText) continue;
    if ((cs.overflowX === 'hidden' || cs.overflowX === 'clip') && cs.textOverflow !== 'ellipsis' && el.scrollWidth > el.clientWidth + 3) {
      out.clipped.push({ tag: el.tagName, cls: String(el.className).slice(0, 40), sw: el.scrollWidth, cw: el.clientWidth, t: (el.textContent || '').trim().slice(0, 40) });
    }
    if (r.right > window.innerWidth + 2 && cs.position !== 'fixed') {
      let sc = null, p = el.parentElement;
      while (p && p !== document.body) { const ps = getComputedStyle(p); if (ps.overflowX === 'auto' || ps.overflowX === 'scroll') { sc = p; break; } p = p.parentElement; }
      if (!sc) out.offscreen.push({ tag: el.tagName, cls: String(el.className).slice(0, 40), right: Math.round(r.right), t: (el.textContent || '').trim().slice(0, 40) });
    }
    if (out.clipped.length >= 4 && out.offscreen.length >= 4) break;
  }
  return out;
};

(async () => {
  const browser = await chromium.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true });
  const ctx = await browser.newContext({ viewport: { width: 390, height: 844 } });
  const page = await ctx.newPage();
  const errs = [];
  page.on('pageerror', e => errs.push('PAGEERROR ' + e.message));
  page.on('console', m => { if (m.type() === 'error' && !/favicon|404/.test(m.text())) errs.push('CONSOLE ' + m.text()); });
  const wait = (ms = 160) => page.waitForTimeout(ms);
  const rows = [];
  const shots = new Set();
  const snap = async (name) => { if (!shots.has(name)) { shots.add(name); await page.screenshot({ path: path.join(SHOTS, `matrix-${name}.png`), fullPage: false }); } };

  await page.goto(BASE); await wait(400);
  await page.evaluate(() => { HIS.resetDemo(); history.replaceState(null, '', location.pathname + location.search + '#/login'); });
  await page.reload(); await wait(500);

  // ================= 公众端矩阵 =================
  await page.click('[data-action="login-mode"][data-mode="public"]'); await wait(150);
  await page.fill('#login-username', 'public01'); await page.fill('#login-password', 'Patient@2026');
  await page.click('.login-form button[type="submit"]'); await wait(600);
  let pubTotal = 0, pubBad = 0;
  for (const vp of VIEWPORTS) {
    await page.setViewportSize({ width: vp.w, height: vp.h });
    for (const theme of ['light', 'dark']) {
      for (const font of ['standard', 'large', 'extra_large']) {
        for (const lang of ['zh-CN', 'en-US']) {
          await page.evaluate(({ theme, font, lang }) => {
            const a = HIS.getDb().publicAccounts.find(x => x.id === 'pa01');
            a.prefs = { language: lang, theme, fontSize: font, elderlyMode: false };
            localStorage.setItem('his.prototype.db.v1', JSON.stringify(HIS.getDb()));
          }, { theme, font, lang });
          await page.reload(); await wait(260);
          for (const pg of PUBLIC_PAGES) {
            await page.evaluate(p => { location.hash = '#/public/' + p; }, pg); await wait(180);
            const r = await page.evaluate(CHECK_JS);
            pubTotal++;
            const bad = r.sw > r.iw + 1 || r.clipped.length || r.offscreen.length;
            if (bad) { pubBad++; rows.push({ scope: '公众端', vp: vp.n, theme, font, lang, page: pg, ...r }); }
            if (pg === 'home' && ((vp.w === 360 && theme === 'dark' && font === 'extra_large' && lang === 'en-US') || (vp.w === 390 && theme === 'light' && font === 'standard' && lang === 'zh-CN'))) await snap(`public-${vp.w}-${theme}-${font}-${lang}`);
          }
        }
      }
    }
  }
  // 老年模式抽样（390 宽，中文，浅色）
  await page.setViewportSize({ width: 390, height: 844 });
  await page.evaluate(() => { const a = HIS.getDb().publicAccounts.find(x => x.id === 'pa01'); a.prefs = { language: 'zh-CN', theme: 'light', fontSize: 'extra_large', elderlyMode: true }; localStorage.setItem('his.prototype.db.v1', JSON.stringify(HIS.getDb())); });
  await page.reload(); await wait(300);
  let elderOk = true;
  for (const pg of PUBLIC_PAGES) {
    await page.evaluate(p => { location.hash = '#/public/' + p; }, pg); await wait(180);
    const r = await page.evaluate(CHECK_JS);
    if (r.sw > r.iw + 1 || r.clipped.length || r.offscreen.length) { elderOk = false; rows.push({ scope: '公众端-老年模式', vp: '390-手机', theme: 'light', font: 'extra_large', lang: 'zh-CN', page: pg, ...r }); }
  }
  await page.evaluate(() => { location.hash = '#/public/home'; }); await wait(200); await snap('public-390-elder');
  // 游客态抽样
  await page.evaluate(() => { localStorage.removeItem('his.prototype.session.v1'); history.replaceState(null, '', location.pathname + location.search + '#/login'); }); await page.reload(); await wait(350);
  await page.click('[data-action="guest-browse"]'); await wait(300);
  const guest = await page.evaluate(CHECK_JS);
  const guestOk = guest.sw <= guest.iw + 1 && !guest.clipped.length && !guest.offscreen.length;
  await snap('guest-390');

  // ================= 员工端矩阵 =================
  let staffTotal = 0, staffBad = 0;
  for (const role of Object.keys(STAFF)) {
    await page.evaluate(() => { localStorage.removeItem('his.prototype.session.v1'); history.replaceState(null, '', location.pathname + location.search + '#/login'); });
    await page.reload(); await wait(350);
    await page.click('[data-action="login-mode"][data-mode="staff"]'); await wait(150);
    await page.fill('#login-username', CREDS[role][0]); await page.fill('#login-password', CREDS[role][1]);
    await page.click('.login-form button[type="submit"]'); await wait(500);
    for (const vp of VIEWPORTS) {
      await page.setViewportSize({ width: vp.w, height: vp.h }); await wait(200);
      for (const t of STAFF[role]) {
        await page.evaluate(tab => { const b = document.querySelector(`[data-action="staff-tab"][data-tab="${tab}"]`); if (b) b.click(); }, t); await wait(240);
        const r = await page.evaluate(CHECK_JS);
        staffTotal++;
        const bad = r.sw > r.iw + 1 || r.clipped.length || r.offscreen.length;
        if (bad) { staffBad++; rows.push({ scope: '员工端', role, vp: vp.n, theme: 'light', font: 'standard', lang: 'zh-CN', page: t, ...r }); }
        if ((role === 'PHARMACIST' && t === 'dispense' && vp.w === 390) || (role === 'PHARMACIST' && t === 'returns' && vp.w === 1440) || (role === 'OUTPATIENT_DOCTOR' && t === 'workbench' && vp.w === 768) || (role === 'ROOT' && t === 'release' && vp.w === 390) || (role === 'REGISTRATION_CASHIER' && t === 'payments' && vp.w === 390) || (role === 'CHECK_DOCTOR' && t === 'work' && vp.w === 768)) await snap(`staff-${role}-${t}-${vp.w}`);
      }
    }
  }

  const total = pubTotal + staffTotal + 1;
  const bad = pubBad + staffBad + (elderOk ? 0 : 1) + (guestOk ? 0 : 1);
  const lines = ['# 张鹏飞 · 全组多端回归矩阵日志', `执行时间：${new Date().toISOString()}`, '环境：Chrome headless · 交互原型.html',
    `矩阵：公众端 ${VIEWPORTS.length} 视口 × 2 主题 × 3 字号 × 2 语言 × ${PUBLIC_PAGES.length} 页面 = ${pubTotal} 次；员工端 7 角色 ${Object.values(STAFF).flat().length} 个页签 × ${VIEWPORTS.length} 视口 = ${staffTotal} 次；另含老年模式 7 页 + 游客态 1 次`,
    `结果：${total - bad} / ${total} 通过（横向溢出/文本裁切/越界元素均为 0 视为通过）`, '', `页面脚本错误：${errs.length ? errs.join(' | ') : '无'}`, ''];
  if (rows.length) { lines.push('## 需关注项'); for (const r of rows.slice(0, 80)) lines.push(JSON.stringify(r)); }
  fs.writeFileSync(path.join(LOGS, 'responsive-matrix-detail.json'), JSON.stringify({ total, bad, pubTotal, pubBad, staffTotal, staffBad, elderOk, guestOk, errs, rows }, null, 1));
  fs.writeFileSync(path.join(LOGS, 'responsive-matrix.log'), lines.join('\n'));
  console.log(`matrix: ${total - bad}/${total} passed; pubBad=${pubBad}, staffBad=${staffBad}, elderOk=${elderOk}, guestOk=${guestOk}, errs=${errs.length}`);
  rows.slice(0, 10).forEach(r => console.log(JSON.stringify(r).slice(0, 300)));
  await browser.close();
})().catch(e => { console.error('FATAL', e); process.exit(1); });
