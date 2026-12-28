// 张鹏飞交付范围端到端冒烟：药房工作台（发药 → 退药核收 → 退药单 → 入库 → 库存流水）+ 移动端不横向溢出
// 运行前需：后端 8080 已启动、前端 5173 已启动、数据库为种子状态（his/init-db.bat）。
// 运行：node e2e/pharmacy-flow.mjs
import { chromium } from 'playwright-core'
import fs from 'node:fs'
import path from 'node:path'

const BASE = process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const shotsDir = path.resolve(process.cwd(), '../docs/screenshots')
fs.mkdirSync(shotsDir, { recursive: true })

let passed = 0
function ok(msg) { passed += 1; console.log('  [PASS]', msg) }
function fail(msg) { console.error('  [FAIL]', msg); throw new Error(msg) }

const browser = await chromium.launch({ executablePath: CHROME, headless: true })
const page = await browser.newPage({ viewport: { width: 1400, height: 920 } })
const pageErrors = []
page.on('pageerror', (e) => pageErrors.push(e.message))
page.on('console', (msg) => { if (msg.type() === 'error') console.log('  [console.error]', msg.text()) })

async function waitMessage(text) {
  await page.locator('.el-message', { hasText: text }).first().waitFor({ state: 'visible', timeout: 10000 })
}

try {
  // 1. 登录后直达药房工作台
  await page.goto(BASE + '/staff/login', { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill('pharm01')
  await page.locator('#login-password').fill('Pharma@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL('**/staff/pharmacy/workbench', { timeout: 10000 })
  await page.locator('main').getByRole('heading', { name: '药房工作台' }).waitFor({ timeout: 10000 })
  await page.locator('.order-card', { hasText: 'RX-DEMO-0002' }).waitFor({ state: 'visible', timeout: 10000 })
  const pendingCard = page.locator('.order-card', { hasText: 'RX-DEMO-0002' })
  const pendingText = await pendingCard.innerText()
  if (!pendingText.includes('感冒清热颗粒') || !pendingText.includes('当前库存 60 盒') || !pendingText.includes('STL-DEMO-0006') || !pendingText.includes('王建国')) {
    fail('pending card missing expected prescription / stock / settlement info')
  }
  ok('pharm01 lands on /staff/pharmacy/workbench and sees paid prescription RX-DEMO-0002 awaiting dispensing')
  await page.screenshot({ path: path.join(shotsDir, 'zpf-pharmacy-dispense-pending.png'), fullPage: true })

  // 2. 发药并扣减库存
  await pendingCard.getByRole('button', { name: '发药并扣减库存' }).click()
  const confirmBox = page.locator('.el-message-box', { hasText: '确认发药' })
  await confirmBox.waitFor({ state: 'visible', timeout: 5000 })
  await confirmBox.locator('.el-button--primary').click()
  await waitMessage('发药成功')
  await page.locator('.empty', { hasText: '暂无待发药处方' }).waitFor({ state: 'visible', timeout: 10000 })
  ok('dispensing RX-DEMO-0002 succeeds and pending list becomes empty')

  // 3. 退药核收（第一阶段）
  await page.getByRole('tab', { name: /退药核收/ }).click()
  const dispensedCard = page.locator('.order-card', { hasText: 'RX-DEMO-0002' })
  await dispensedCard.waitFor({ state: 'visible', timeout: 10000 })
  const dispensedText = await dispensedCard.innerText()
  if (!dispensedText.includes('发药记录 DSP') || !dispensedText.includes('可核收退药') || !dispensedText.includes('已发药')) {
    fail('dispensed card missing dispensing record or returnable hint')
  }
  await dispensedCard.getByRole('button', { name: '核验并接收退回药品' }).click()
  const promptBox = page.locator('.el-message-box', { hasText: '退药核收' })
  await promptBox.waitFor({ state: 'visible', timeout: 5000 })
  await promptBox.locator('input').fill('患者要求退药（E2E 测试）')
  await promptBox.locator('.el-button--primary').click()
  await waitMessage('退药核收成功')
  await page.getByRole('tab', { name: /退药单/ }).click()
  const orderCard = page.locator('.order-card', { hasText: '待退费（等收费员）' }).first()
  await orderCard.waitFor({ state: 'visible', timeout: 10000 })
  const orderText = await orderCard.innerText()
  if (!orderText.includes('王建国') || !orderText.includes('感冒清热颗粒 × 1盒') || !orderText.includes('患者要求退药（E2E 测试）') || !orderText.includes('处方 RX-DEMO-0002')) {
    fail('new return order card missing expected content')
  }
  ok('return acceptance creates WAIT_REFUND return order with restored stock and reason')
  await page.screenshot({ path: path.join(shotsDir, 'zpf-pharmacy-return-order.png'), fullPage: true })

  // 4. 入库
  await page.getByRole('tab', { name: /库存与入库调整/ }).click()
  const drugRow = page.locator('tbody tr', { hasText: 'D-AMOX' })
  await drugRow.waitFor({ state: 'visible', timeout: 10000 })
  if (!(await drugRow.innerText()).includes('100')) fail('initial D-AMOX stock should be 100')
  await drugRow.getByRole('button', { name: '入库', exact: true }).click()
  const dialog = page.locator('.el-dialog', { hasText: '药品入库' })
  await dialog.waitFor({ state: 'visible', timeout: 5000 })
  await dialog.locator('input[type="number"]').fill('2')
  await dialog.locator('textarea').fill('采购入库（E2E 测试）')
  await dialog.getByRole('button', { name: '确认入库' }).click()
  await waitMessage('入库成功')
  await page.waitForFunction(() => {
    const rows = Array.from(document.querySelectorAll('tbody tr'))
    const row = rows.find((r) => r.textContent && r.textContent.includes('D-AMOX'))
    return row && /102\s*盒/.test(row.textContent)
  }, null, { timeout: 10000 })
  ok('inbound +2 on D-AMOX updates stock 100 -> 102')
  await page.screenshot({ path: path.join(shotsDir, 'zpf-pharmacy-stock.png'), fullPage: true })

  // 5. 库存流水
  await page.getByRole('tab', { name: /库存流水/ }).click()
  await page.locator('.data-table tbody tr', { hasText: '发药出库' }).waitFor({ state: 'visible', timeout: 10000 })
  const flowText = await page.locator('.table-wrap').innerText()
  for (const expected of ['入库', '+2', '100 → 102', '发药出库', '-1', '60 → 59', '退药回补', '+1', '59 → 60', '采购入库（E2E 测试）']) {
    if (!flowText.includes(expected)) fail('stock flow table missing: ' + expected)
  }
  ok('stock flows show DISPENSE_OUT 60->59, RETURN_IN 59->60 and INBOUND 100->102')
  await page.screenshot({ path: path.join(shotsDir, 'zpf-pharmacy-flows.png'), fullPage: true })

  // 6. 药品目录维护（AP-01 已确认归药房管理员）
  await page.getByRole('tab', { name: /药品目录维护/ }).click()
  await page.getByRole('button', { name: /新增药品/ }).click()
  const catDialog = page.locator('.el-dialog', { hasText: '新增演示药品' })
  await catDialog.waitFor({ state: 'visible', timeout: 5000 })
  const field = (label) => catDialog.locator('.field').filter({ hasText: label }).locator('input').first()
  await field('药品编码').fill('D-AP01-E2E')
  await field('中文名').fill('AP-01 确认演示药')
  await field('英文名').fill('AP01 Demo Drug')
  await field('规格').fill('0.1g×10片')
  await field('单位').fill('盒')
  await field('单价').fill('12.50')
  await catDialog.getByRole('button', { name: '保存目录' }).click()
  await waitMessage('新增成功')
  const newRow = page.locator('tbody tr', { hasText: 'D-AP01-E2E' })
  await newRow.waitFor({ state: 'visible', timeout: 10000 })
  const newRowText = await newRow.innerText()
  if (!newRowText.includes('AP-01 确认演示药') || !newRowText.includes('¥12.50') || !newRowText.includes('0 盒')) {
    fail('new drug catalog row missing expected content: ' + newRowText)
  }
  ok('AP-01 confirmed: pharmacist adds drug D-AP01-E2E with stock 0 and price 12.50')
  await catDialog.waitFor({ state: 'hidden', timeout: 5000 })
  await page.waitForTimeout(1800)
  await page.screenshot({ path: path.join(shotsDir, 'zpf-pharmacy-catalog.png'), fullPage: true })

  // 7. 移动端视口不横向溢出
  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByRole('tab', { name: /待发药/ }).click()
  await page.waitForTimeout(300)
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
  if (overflow > 1) fail('mobile horizontal overflow: ' + overflow)
  ok('mobile 390px viewport has no horizontal page overflow')
  await page.screenshot({ path: path.join(shotsDir, 'zpf-pharmacy-mobile.png'), fullPage: true })
  await page.setViewportSize({ width: 1400, height: 920 })

  if (pageErrors.length) fail('page errors: ' + pageErrors.join(' | '))
  ok('no page errors during pharmacy E2E flow')

  console.log(`\nPharmacy E2E: ${passed} steps passed`)
} finally {
  await browser.close()
}
