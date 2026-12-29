// RC4 收费/挂号端模糊搜索回归（真实Edge）：81条号源下按漏字错字找科室/医生；窗口挂号两个选择器支持跨字/错字；
// 挂号单、患者、收费单、凭据、管理员员工列表用typ/部分字仍能命中；确认不是只做后端精准SQL LIKE。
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
const shotDir = process.env.RC4_SCREENSHOT_DIR ? path.resolve(process.env.RC4_SCREENSHOT_DIR) : null
if (shotDir) fs.mkdirSync(shotDir, { recursive: true })
let passed = 0; const errors = []
function ok(message) { passed += 1; console.log(`PASS ${String(passed).padStart(2, '0')}: ${message}`) }
function assert(condition, message) { if (!condition) throw new Error(message) }
async function shot(page, name) { if (shotDir) await page.screenshot({ path: path.join(shotDir, name + '.png'), fullPage: true }) }
async function rows(page, scope = page) { return scope.locator('.el-table__body tbody tr:visible').allInnerTexts() }
async function loginStaff(context, username, password, expectedUrl, label) {
  const page = await context.newPage()
  page.on('pageerror', (e) => errors.push(`${label}: ${e.message}`))
  page.on('console', (m) => { if (m.type() === 'error') errors.push(`${label}: ${m.text()}`) })
  await page.goto(`${BASE}/staff/login`, { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill(username)
  await page.locator('#login-password').fill(password)
  await page.locator('#login-submit').click()
  await page.waitForURL(`**${expectedUrl}`, { timeout: 12000 })
  return page
}

const browser = await chromium.launch({ executablePath, headless: true })
try {
  const cashierCtx = await browser.newContext({ viewport: { width: 1500, height: 950 } })
  const page = await loginStaff(cashierCtx, 'reg01', 'Cashier@2026', '/staff/cashier/schedules', 'cashier')

  // 1. 收费员号源查询：以前81行+只有日期/时段筛选，现在按科室/医生/日期/时段即时模糊筛。
  await page.locator('.el-table__body tbody tr').first().waitFor({ timeout: 10000 })
  const initialScheduleRows = await page.locator('.el-table__body tbody tr').count()
  assert(initialScheduleRows === 81, `收费号源初始行数异常: ${initialScheduleRows}`)
  const scheduleSearch = page.locator('[data-testid="cashier-schedule-search"]')
  await scheduleSearch.fill('高雪压')
  await page.waitForTimeout(120)
  let texts = await rows(page)
  assert(texts.length === 2 && texts.every((x) => x.includes('高血压门诊') && x.includes('林知远')), `号源错字“高雪压”未命中高血压/林知远: ${texts.length} ${texts.slice(0, 3)}`)
  await shot(page, 'rc4-10-cashier-schedule-fuzzy-typo')
  await scheduleSearch.fill('林知远')
  await page.waitForTimeout(100)
  texts = await rows(page)
  assert(texts.length === 2 && texts.every((x) => x.includes('林知远')), `医生姓名部分字未命中: ${texts.length}`)
  await scheduleSearch.fill('内分泌')
  await page.waitForTimeout(100)
  texts = await rows(page)
  assert(texts.length >= 2 && texts.every((x) => /内分泌|糖尿病/.test(x)), `科室部分字“内分泌”匹配范围异常: ${texts.length}`)
  await page.getByRole('button', { name: '重置', exact: true }).click()
  await page.waitForTimeout(250)
  assert((await scheduleSearch.inputValue()) === '' && (await page.locator('.el-table__body tbody tr').count()) === 81, '重置应清空模糊词并恢复全部号源')
  ok('①收费员号源查询：错字“高雪压”命中2条高血压/林知远排班，姓名、内分泌部分字均命中；重置恢复81条')

  // 2. 窗口挂号：患者选择器和排班选择器支持自定义模糊搜索，仍能正常选中真实对象。
  await page.goto(`${BASE}/staff/cashier/registration`, { waitUntil: 'networkidle' })
  const patientSelect = page.locator('[data-testid="cashier-patient-select"]')
  await patientSelect.waitFor({ timeout: 8000 })
  await patientSelect.click()
  await patientSelect.locator('input').fill('王建果')
  const optionLocator = page.locator('.el-select-dropdown:visible .el-select-dropdown__item')
  await optionLocator.first().waitFor({ timeout: 5000 })
  let options = await optionLocator.allInnerTexts()
  assert(options.length >= 1 && options.every((x) => x.includes('王建国')), `患者错字“王建果”应只命中王建国: ${options}`)
  await optionLocator.filter({ hasText: '王建国' }).first().click()
  assert((await patientSelect.innerText()).includes('王建国'), '患者真实选择未生效')
  const scheduleSelect = page.locator('[data-testid="cashier-schedule-select"]')
  await scheduleSelect.click()
  await scheduleSelect.locator('input').fill('高雪压')
  await page.waitForTimeout(250)
  options = await optionLocator.allInnerTexts()
  assert(options.length === 2 && options.every((x) => x.includes('高血压门诊') && x.includes('林知远')), `排班选择器错字未命中高血压门诊: ${options}`)
  await shot(page, 'rc4-11-cashier-registration-fuzzy-select')
  await optionLocator.first().click()
  assert((await scheduleSelect.innerText()).includes('高血压门诊') && (await scheduleSelect.innerText()).includes('林知远'), '排班真实选择未生效')
  ok('②窗口挂号：患者选择器错字“王建果”命中王建国；排班选择器错字“高雪压”只列出2条高血压/林知远排班并成功选中真实对象')

  // 3. 挂号单列表：原有关键字框改为客户端模糊筛选（仍受状态/渠道服务端筛选约束）。
  await page.getByRole('tab', { name: '挂号单查询' }).click()
  const regKeyword = page.locator('[data-testid="cashier-registration-keyword"]')
  await regKeyword.waitFor({ state: 'visible', timeout: 5000 })
  const visiblePane = page.locator('.el-tab-pane:visible')
  await visiblePane.locator('.el-table__body tbody tr').first().waitFor({ timeout: 8000 })
  const beforeReg = (await rows(page, visiblePane)).length
  await regKeyword.fill('王建果')
  await page.waitForTimeout(150)
  texts = await rows(page, visiblePane)
  assert(beforeReg >= 1 && texts.length >= 1 && texts.every((x) => x.includes('王建国')), `挂号单错字模糊失败: ${beforeReg} -> ${texts.length}`)
  ok(`③挂号单查询：错字“王建果”由${beforeReg}条筛为王建国${texts.length}条，不再依赖后端精准关键词`)

  // 4. 患者建档查档。
  await page.goto(`${BASE}/staff/cashier/patients`, { waitUntil: 'networkidle' })
  const patientKeyword = page.locator('[data-testid="cashier-patient-keyword"]')
  await page.locator('.el-table__body tbody tr').first().waitFor({ timeout: 8000 })
  const beforePatients = await page.locator('.el-table__body tbody tr').count()
  await patientKeyword.fill('王建果')
  await page.waitForTimeout(120)
  texts = await rows(page)
  assert(beforePatients === 4 && texts.length === 1 && texts[0].includes('王建国'), `患者查档错字筛选异常: ${beforePatients} -> ${texts.length}`)
  await patientKeyword.fill('')
  await page.waitForTimeout(120)
  assert(await page.locator('.el-table__body tbody tr').count() === 4, '清空患者模糊词未恢复4条')
  ok('④患者建档查档：4条中错字“王建果”唯一命中王建国，清空恢复全部4条')

  // 5. 收费办理（默认WAIT_PAY）及凭据查询：用同一模糊名单验证真实业务行。
  await page.goto(`${BASE}/staff/cashier/settlements`, { waitUntil: 'networkidle' })
  const settleKeyword = page.locator('[data-testid="cashier-settlement-keyword"]')
  await page.locator('.el-table__body tbody tr').first().waitFor({ timeout: 8000 })
  const beforeSettles = await page.locator('.el-table__body tbody tr').count()
  await settleKeyword.fill('王建果')
  await page.waitForTimeout(150)
  texts = await rows(page)
  assert(beforeSettles >= 1 && texts.length >= 1 && texts.every((x) => x.includes('王建国')), `收费办理错字筛选异常: ${beforeSettles} -> ${texts.length}`)
  await page.goto(`${BASE}/staff/cashier/receipts`, { waitUntil: 'networkidle' })
  const receiptKeyword = page.locator('[data-testid="cashier-receipt-keyword"]')
  await page.locator('.el-table__body tbody tr').first().waitFor({ timeout: 8000 })
  const beforeReceipts = await page.locator('.el-table__body tbody tr').count()
  await receiptKeyword.fill('王建果')
  await page.waitForTimeout(150)
  texts = await rows(page)
  assert(beforeReceipts >= 1 && texts.length >= 1 && texts.every((x) => x.includes('王建国')), `凭据查询错字筛选异常: ${beforeReceipts} -> ${texts.length}`)
  ok(`⑤收费办理(待收费${beforeSettles}条)与凭据查询(${beforeReceipts}条)：错字“王建果”都保留真实王建国记录，无结果变有结果`)
  assert(errors.length === 0, '收费端浏览器异常: ' + errors.join(' | '))
  ok('收费端真实Edge无未捕获异常/console.error')
  await cashierCtx.close()

  // 6. 管理员员工列表：46员工包含36个新教学医生后，错字/部分字仍能找到目标，不要求登录全部账号。
  const adminCtx = await browser.newContext({ viewport: { width: 1500, height: 950 } })
  const admin = await loginStaff(adminCtx, 'root', 'Root@2026', '/staff/admin/staff', 'root')
  await admin.locator('.el-table__body tbody tr').first().waitFor({ timeout: 10000 })
  const initialStaff = await admin.locator('.el-table__body tbody tr').count()
  assert(initialStaff === 46, `管理员员工列表应46条，实际${initialStaff}`)
  const staffKeyword = admin.locator('[data-testid="admin-staff-keyword"]')
  await staffKeyword.fill('林知园')
  await admin.waitForTimeout(150)
  let staffTexts = await admin.locator('.el-table__body tbody tr').allInnerTexts()
  assert(staffTexts.length === 1 && staffTexts[0].includes('林知远') && staffTexts[0].includes('doctor04'), `管理员错字姓名“林知园”未命中林知远/doctor04: ${staffTexts.length}`)
  await staffKeyword.fill('doctorl6')
  await admin.waitForTimeout(150)
  staffTexts = await admin.locator('.el-table__body tbody tr').allInnerTexts()
  assert(staffTexts.some((x) => x.includes('doctor16')) && staffTexts.some((x) => x.includes('方启航')), '管理员账号轻微错字未命中doctor16/方启航')
  await shot(admin, 'rc4-12-admin-staff-fuzzy')
  ok(`⑥管理员员工列表：46人（含新36医生）中错字“林知园”唯一命中doctor04林知远，账号轻微错字“doctorl6”命中doctor16方启航`)
  assert(errors.length === 0, '全测试浏览器异常: ' + errors.join(' | '))
  console.log(`\nSTAFF FUZZY SEARCH RECTIFIED UX: ${passed} checks passed`)
  await adminCtx.close()
} catch (error) {
  console.error('\nSTAFF FUZZY SEARCH FAILED:', error.message)
  process.exitCode = 1
  for (const context of browser.contexts()) for (const p of context.pages()) await shot(p, 'rc4-staff-search-failure').catch(() => {})
} finally { await browser.close() }
