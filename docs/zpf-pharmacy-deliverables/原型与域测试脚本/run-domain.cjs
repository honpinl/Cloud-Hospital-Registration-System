const { chromium } = require('playwright-core');
const fs = require('fs');
const path = require('path');
(async () => {
  const browser = await chromium.launch({ executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true });
  const page = await (await browser.newContext({ viewport: { width: 1280, height: 800 } })).newPage();
  await page.goto('http://127.0.0.1:8765/' + encodeURIComponent('东软云医院挂号系统-交互原型.html') + '#/login');
  await page.waitForTimeout(600);
  await page.addScriptTag({ path: path.join(__dirname, 'domain-suite.js') });
  const res = await page.evaluate(() => window.__runDomainSuite());
  const lines = [`# 张鹏飞 · 药房药库域自动化用例执行日志`, `执行时间：${res.at}`, `环境：Chrome headless · 交互原型.html · window.HIS.ops`, `结果：${res.pass} / ${res.total} 通过`, ''];
  for (const r of res.rows) lines.push(`${r.ok ? 'PASS' : 'FAIL'}  ${r.id}  ${r.title}\n      ${r.detail}`);
  fs.writeFileSync(path.join(__dirname, '..', 'logs', 'domain-55.log'), lines.join('\n'));
  console.log(`domain: ${res.pass}/${res.total}`);
  res.rows.filter(r => !r.ok).forEach(r => console.log('FAIL', r.id, r.title, '=>', r.detail));
  await browser.close();
})().catch(e => { console.error(e); process.exit(1); });
