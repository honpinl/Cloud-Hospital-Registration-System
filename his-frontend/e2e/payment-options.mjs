// P1-A支付选项验收：医生医技/处方与收费办理均显示模拟现金、模拟线上、医保卡（演示）；收费选医保出现模拟读卡。
// 前置：后端8080、前端5173、官方his_cloud为当前种子；会接诊王建国，运行后请重置。仅Edge/Chromium headless。
// 运行：node e2e/payment-options.mjs；CHROME_PATH、FTC_SCREENSHOT_DIR可覆盖。
import { chromium } from 'playwright-core'
import fs from 'node:fs'
import path from 'node:path'

const BASE = process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const executablePath = [
  process.env.CHROME_PATH,
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
].find((candidate) => candidate && fs.existsSync(candidate))
if (!executablePath) throw new Error('No Chromium-based browser found; set CHROME_PATH')
const shotDir = process.env.FTC_SCREENSHOT_DIR ? path.resolve(process.env.FTC_SCREENSHOT_DIR) : path.resolve(process.cwd(), '../docs/screenshots')
fs.mkdirSync(shotDir, { recursive: true })
let passed = 0
function ok(message) { passed += 1; console.log(`PASS ${String(passed).padStart(2, '0')}: ${message}`) }
function assert(condition, message) { if (!condition) throw new Error(message) }
const expected = ['模拟现金', '模拟线上', '医保卡（演示）']
const browser = await chromium.launch({ executablePath, headless: true })
const errors = []
async function login(page, username, password, target) {
  await page.goto(`${BASE}/staff/login`, { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill(username)
  await page.locator('#login-password').fill(password)
  await page.locator('#login-submit').click()
  await page.waitForURL(`**${target}`, { timeout: 10000 })
}
try {
  // 1. 医生端：接诊后读取官方医技编辑器真实渲染的支付方式。
  const doctorContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const doctorPage = await doctorContext.newPage()
  doctorPage.on('pageerror', (error) => errors.push(`doctor: ${error.message}`))
  await login(doctorPage, 'doctor01', 'Doctor@2026', '/staff/doctor/workbench')
  const waitRow = doctorPage.locator('.el-tab-pane').first().locator('.el-table__row').first()
  await waitRow.waitFor({ state: 'visible', timeout: 10000 })
  await waitRow.getByRole('button', { name: '接诊' }).click()
  await doctorPage.locator('.el-message-box').locator('.el-button--primary').click()
  await doctorPage.waitForURL('**/staff/doctor/consultation/1', { timeout: 10000 })
  const doctorOptions = doctorPage.locator('.tech-panel .payment-option')
  await doctorOptions.first().waitFor({ state: 'visible', timeout: 10000 })
  const doctorLabels = (await doctorOptions.allInnerTexts()).map((text) => text.trim())
  assert(JSON.stringify(doctorLabels) === JSON.stringify(expected), `医生支付选项异常: ${doctorLabels}`)
  const rxLabels = (await doctorPage.locator('.prescription-panel .payment-line .el-radio').allInnerTexts()).map((text) => text.trim())
  assert(rxLabels.length === 3 && expected.every((label) => rxLabels.includes(label)), `处方支付选项异常: ${rxLabels}`)
  await doctorPage.locator('.tech-panel').scrollIntoViewIfNeeded()
  await doctorPage.screenshot({ path: path.join(shotDir, 'P1支付-医生端三种方式.png'), fullPage: true })
  ok('医生诊次页官方医技/处方编辑器实际渲染“模拟现金/模拟线上/医保卡（演示）”三项')
  await doctorContext.close()

  // 2. 收费端：真实收费弹窗显示三项，选择医保卡（演示）时挂载模拟读卡控件，仍不连接真实设备。
  const cashierContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
  const cashierPage = await cashierContext.newPage()
  cashierPage.on('pageerror', (error) => errors.push(`cashier: ${error.message}`))
  await login(cashierPage, 'reg01', 'Cashier@2026', '/staff/cashier/schedules')
  await cashierPage.goto(BASE + '/staff/cashier/settlements', { waitUntil: 'networkidle' })
  await cashierPage.locator('.el-table__body tr').first().waitFor({ timeout: 10000 })
  const payableRow = cashierPage.locator('.el-table__body tr', { hasText: 'TO-DEMO-0001' })
  await payableRow.waitFor({ state: 'visible', timeout: 10000 })
  await payableRow.getByRole('button', { name: '收费', exact: true }).click()
  const detailDialog = cashierPage.locator('.el-dialog', { hasText: '收费明细' })
  await detailDialog.getByRole('button', { name: '收费', exact: true }).click()
  const payDialog = cashierPage.locator('.el-dialog', { hasText: '确认收费' })
  await payDialog.waitFor({ state: 'visible', timeout: 5000 })
  const cashierLabels = (await payDialog.locator('.el-radio-button').allInnerTexts()).map((text) => text.trim())
  assert(JSON.stringify(cashierLabels) === JSON.stringify(expected), `收费支付选项异常: ${cashierLabels}`)
  const medicalOption = payDialog.locator('.el-radio-button', { hasText: '医保卡（演示）' })
  if (!(await medicalOption.evaluate((el) => el.classList.contains('is-active')))) await medicalOption.click()
  const reader = payDialog.locator('[data-testid="medical-card-demo"]')
  await reader.waitFor({ state: 'visible', timeout: 5000 })
  const readerText = await reader.innerText()
  assert(readerText.includes('不连接真实医保网络') && readerText.includes('模拟读卡成功') && readerText.includes('模拟读卡失败'), '收费端医保卡演示未提供明确边界及成功/失败读卡控件')
  await payDialog.screenshot({ path: path.join(shotDir, 'P1支付-收费端医保演示读卡.png') })
  ok('收费办理弹窗实际渲染三种方式；选择医保卡（演示）后出现模拟读卡成功/失败控件及教学边界')
  await cashierContext.close()
  assert(errors.length === 0, `存在未捕获页面异常: ${errors.join(' | ')}`)
  ok('医生/收费两个独立浏览器上下文全程无未捕获页面异常')
  console.log(`\nPAYMENT OPTIONS E2E: ${passed} checks passed`)
} catch (error) {
  console.error(error)
  process.exitCode = 1
} finally {
  await browser.close()
}
