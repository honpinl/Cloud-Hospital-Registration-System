// 范天辰本域浏览器验收：医生登录 → 待诊接诊 → 正式保存病历 → 开立医技申请 → 列表刷新。
// 运行前：后端 8080、前端 5173、临时/演示库处于种子状态，doctor01 有待诊挂号单 1。
// 运行：node e2e/doctor-flow.mjs；可用 CHROME_PATH 指定浏览器、FTC_SCREENSHOT_DIR 指定截图目录。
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

const shotDir = process.env.FTC_SCREENSHOT_DIR
  ? path.resolve(process.env.FTC_SCREENSHOT_DIR)
  : path.resolve(process.cwd(), '../docs/screenshots')
fs.mkdirSync(shotDir, { recursive: true })

let passed = 0
function ok(message) {
  passed += 1
  console.log(`PASS ${String(passed).padStart(2, '0')}: ${message}`)
}
function assert(condition, message) {
  if (!condition) throw new Error(message)
}

const browser = await chromium.launch({ executablePath, headless: true })
const page = await browser.newPage({ viewport: { width: 1440, height: 1000 } })
const pageErrors = []
page.on('pageerror', (error) => pageErrors.push(error.message))

async function waitMessage(text) {
  await page.locator('.el-message', { hasText: text }).first().waitFor({ state: 'visible', timeout: 10000 })
}

try {
  await page.goto(`${BASE}/staff/login`, { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill('doctor01')
  await page.locator('#login-password').fill('Doctor@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL('**/staff/doctor/workbench', { timeout: 10000 })
  await page.locator('main').getByRole('heading', { name: '门诊医生工作台' }).waitFor({ timeout: 10000 })
  ok('医生登录后由 doctor.workbench 进入真实工作台而不是占位页')

  const waitRow = page.locator('.el-tab-pane').first().locator('.el-table__row').first()
  await waitRow.waitFor({ state: 'visible', timeout: 10000 })
  const waitText = await waitRow.innerText()
  assert(waitText.includes('王建国') && waitText.includes('待诊'), '待诊队列种子患者/状态不正确')
  await page.screenshot({ path: path.join(shotDir, '医生工作台-待诊队列.png'), fullPage: true })
  ok('本人待诊队列展示患者与待诊状态')

  await waitRow.getByRole('button', { name: '接诊' }).click()
  const confirmBox = page.locator('.el-message-box', { hasText: '确认接诊这位患者' })
  await confirmBox.waitFor({ state: 'visible', timeout: 5000 })
  await confirmBox.locator('.el-button--primary').click()
  await page.waitForURL('**/staff/doctor/consultation/1', { timeout: 10000 })
  await page.locator('.patient-hero').getByRole('heading', { name: '王建国' }).waitFor({ timeout: 10000 })
  assert((await page.locator('.tech-panel').innerText()).includes('开立新的医技申请'), '医生页未挂载李陈继 TechOrderEditor')
  ok('接诊后进入诊次页并挂载医技开单组件')

  const recordPanel = page.locator('.record-panel')
  async function fillText(label, value) {
    const field = recordPanel.locator('.el-form-item').filter({ hasText: label }).locator('textarea').first()
    await field.fill(value)
  }
  await fillText('主诉', '反复咳嗽两天')
  await fillText('现病史', '两天前受凉后出现咳嗽，无发热')
  await fillText('既往史', '否认药物过敏史')
  await fillText('初步诊断', '上呼吸道感染')
  await recordPanel.getByRole('button', { name: '保存病历' }).click()
  await waitMessage('病历已保存')
  await page.waitForFunction(() => {
    const node = document.querySelector('.record-panel .saved-at')
    return node && node.textContent && node.textContent.includes('最近保存')
  }, null, { timeout: 10000 })
  ok('病历正式保存成功并显示服务端保存时间')

  await page.reload({ waitUntil: 'networkidle' })
  await page.locator('.patient-hero').getByRole('heading', { name: '王建国' }).waitFor({ timeout: 10000 })
  const reloaded = page.locator('.record-panel')
  const chiefValue = await reloaded.locator('.el-form-item').filter({ hasText: '主诉' }).locator('textarea').first().inputValue()
  const diagValue = await reloaded.locator('.el-form-item').filter({ hasText: '初步诊断' }).locator('textarea').first().inputValue()
  assert(chiefValue === '反复咳嗽两天' && diagValue === '上呼吸道感染', '刷新后病历数据未恢复')
  ok('刷新诊次页后从服务端恢复已保存病历')

  const orderNumbersBefore = await page.locator('.tech-card .order-no, .tech-card header b').allTextContents()
  const editor = page.locator('.tech-panel .editor-card')
  await editor.locator('.item-option').first().locator('input[type=checkbox]').check()
  await editor.locator('.payment-option').first().locator('input[type=radio]').check()
  await editor.getByRole('button', { name: '开立医技申请' }).click()
  await waitMessage('已开立 1 张申请')
  await page.waitForFunction((before) => {
    const now = Array.from(document.querySelectorAll('.tech-card header b')).map((node) => node.textContent?.trim())
    return now.some((value) => value && !before.includes(value))
  }, orderNumbersBefore, { timeout: 10000 })
  const cards = page.locator('.tech-card')
  const newOrderNumber = (await cards.locator('header b').allTextContents())
    .map((value) => value.trim()).find((value) => !orderNumbersBefore.map((item) => item.trim()).includes(value))
  const newCard = cards.filter({ hasText: newOrderNumber }).first()
  const newCardText = await newCard.innerText()
  assert(newCardText.includes('待缴费') && newCardText.includes('模拟现金'), '新医技申请未显示待缴费或医生所选支付方式')
  assert(newCardText.includes('尚未正式完成'), '未完成申请不应展示正式结果')
  await page.locator('.record-panel').scrollIntoViewIfNeeded()
  await page.screenshot({ path: path.join(shotDir, '医生工作台-接诊处方医技.png'), fullPage: true })
  ok('医生页开立医技申请成功，新待缴单刷新且显示所选方式/未完成提示')

  assert(pageErrors.length === 0, `存在未捕获页面异常：${pageErrors.join(' | ')}`)
  console.log(`\nDOCTOR E2E: ${passed} checks passed; no uncaught page errors`)
} catch (error) {
  await page.screenshot({ path: path.join(shotDir, '医生工作台-e2e失败.png'), fullPage: true }).catch(() => undefined)
  console.error(error)
  process.exitCode = 1
} finally {
  await browser.close()
}
