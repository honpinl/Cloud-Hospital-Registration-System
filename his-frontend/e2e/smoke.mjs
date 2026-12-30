// 端到端页面冒烟（使用本机 Chrome，不额外下载浏览器）
// 运行前需：后端 8080 已启动、前端 5173 已启动、数据库为种子状态。
// 运行：npm run e2e
import { chromium } from 'playwright-core'
import fs from 'node:fs'
import path from 'node:path'

const BASE = process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const shotsDir = process.env.E2E_SCREENSHOT_DIR ? path.resolve(process.env.E2E_SCREENSHOT_DIR) : path.resolve(process.cwd(), '../docs/screenshots')
fs.mkdirSync(shotsDir, { recursive: true })

function ok(msg) { console.log('  [PASS]', msg) }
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
  // 1. 公众端首页 = 离你最近的医院（地图 + 6 家医院列表）；点击医院才进入该院预约挂号页
  await page.goto(BASE + '/', { waitUntil: 'domcontentloaded' })
  await page.locator('[data-testid="nearby-hospitals-page"]').waitFor({ timeout: 12000 })
  await page.locator('[data-testid^="nearby-hospital-card-"]').first().waitFor({ timeout: 12000 })
  const nearbyCards = await page.locator('[data-testid^="nearby-hospital-card-"]').count()
  if (nearbyCards !== 6) fail(`expected 6 nearby hospital cards, got ${nearbyCards}`)
  if (!(await page.locator('.nearby-hero h1').innerText()).includes('离你最近的医院')) fail('home should be the nearest-hospital screen')
  if (await page.locator('[data-testid="registration-explorer"]').count() !== 0) fail('booking explorer must not be shown before choosing a hospital')
  ok('public home renders nearest-hospital landing: 6 Longquanyi hospitals with map; booking explorer opens after choosing a hospital')
  await page.screenshot({ path: path.join(shotsDir, 'portal-home.png'), fullPage: false })
  await page.locator('[data-testid="nearby-hospital-card-1"]').click()
  await page.waitForURL((u) => new URL(u).pathname === '/booking/1', { timeout: 10000 })
  const explorer = page.locator('[data-testid="registration-explorer"]')
  await explorer.locator('[data-testid="registration-date-strip"] .date-card').first().waitFor({ timeout: 10000 })
  const categoryTexts = (await explorer.locator('[data-testid="department-category-chips"] .category-chip strong').allInnerTexts()).map((x) => x.trim())
  const dateCards = await explorer.locator('[data-testid="registration-date-strip"] .date-card').count()
  if (dateCards !== 7 || categoryTexts.length !== 7 || categoryTexts[0] !== '全部' || !categoryTexts.includes('内科') || !categoryTexts.includes('中医')) fail(`hospital-scoped registration explorer unexpected: ${categoryTexts} / ${dateCards}`)
  if (await page.locator('.el-table').count() !== 0) fail('legacy public schedule table is still rendered')
  ok('clicked 区一医院 → /booking/1 renders hospital-scoped explorer: ALL + 6 category chips and 7-day availability strip')

  // 2. 公众登录（原型风格分栏登录页）
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL('**/login**')
  await page.locator('#login-username').waitFor({ timeout: 10000 })
  await page.screenshot({ path: path.join(shotsDir, 'login.png'), fullPage: false })

  // 2.1 演示账号快捷登录 + 顶栏退出登录
  await page.locator('.quick-btn', { hasText: '@public01' }).click()
  await page.waitForURL(BASE + '/', { timeout: 10000 })
  await page.getByText('王建国').first().waitFor({ timeout: 10000 })
  await page.getByRole('button', { name: '退出', exact: true }).click()
  await page.getByRole('button', { name: '登录', exact: true }).waitFor({ timeout: 10000 })
  ok('quick demo login and header logout work')

  // 2.2 表单登录（公众）
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL('**/login**')
  await page.locator('#login-username').fill('public01')
  await page.locator('#login-password').fill('Patient@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL(BASE + '/', { timeout: 10000 })
  await page.getByText('王建国').first().waitFor({ timeout: 10000 })
  // 登录后第一眼为“离你最近的医院”首页，点击区一医院进入预约挂号页
  await page.locator('[data-testid="nearby-hospitals-page"]').waitFor({ timeout: 12000 })
  await page.locator('[data-testid="nearby-hospital-card-1"]').click()
  await page.waitForURL((u) => new URL(u).pathname === '/booking/1', { timeout: 10000 })
  await page.locator('[data-testid="registration-date-strip"] .date-card').first().waitFor({ timeout: 10000 })
  ok('public login lands on nearest-hospital home and header shows account name; choosing a hospital opens its booking page')

  // 3. 线上预约（不预付）：默认科室今日有号→教学模拟医生→可预约时段
  const doctorCard = explorer.locator('[data-testid="registration-doctors"] .doctor-card').first()
  await doctorCard.locator('.doctor-card-head').click()
  await doctorCard.locator('[data-testid="doctor-slot-details"]').getByRole('button', { name: '预约', exact: true }).first().click()
  const bookDialog = page.locator('.el-dialog', { hasText: '确认预约' })
  await bookDialog.waitFor({ timeout: 5000 })
  await bookDialog.locator('.el-select').click()
  await page.locator('.el-select-dropdown__item:visible').first().click()
  await bookDialog.getByRole('button', { name: '确认预约', exact: true }).click()
  // P1-B FR-14：王建国同日已有有效挂号，先显示新提示，用户确认后仍走原预约/退号主链。
  const duplicateDialog = page.locator('.el-dialog').filter({ hasText: '同日重复挂号提示' })
  await duplicateDialog.waitFor({ timeout: 8000 })
  const duplicateText = await duplicateDialog.innerText()
  if (!duplicateText.includes('王建国') || !duplicateText.includes('REG-DEMO-0001') || !duplicateText.includes('爽约信誉')) throw new Error('P1-B duplicate warning incomplete')
  await duplicateDialog.getByRole('button', { name: '已知晓，仍继续预约', exact: true }).click()
  await page.getByText('预约成功，已占用 1 个号源').first().waitFor({ timeout: 10000 })
  ok('online appointment succeeded without prepayment')
  await page.screenshot({ path: path.join(shotsDir, 'portal-book-success.png'), fullPage: false })

  // 4. 我的挂号 → 5 分钟内退号
  await page.getByRole('button', { name: '查看我的挂号' }).click()
  await page.waitForURL('**/my-registrations')
  await page.locator('.el-table__body tr').first().waitFor({ timeout: 10000 })
  const cancelBtn = page.locator('.el-table__body tr').first().getByRole('button', { name: '退号' })
  await cancelBtn.click()
  const cancelDialog = page.locator('.el-dialog', { hasText: '确认退号' })
  await cancelDialog.waitFor({ timeout: 5000 })
  await cancelDialog.locator('textarea').fill('端到端测试退号')
  await cancelDialog.locator('.el-dialog__footer').getByRole('button', { name: '确认', exact: true }).click()
  await waitMessage('退号成功')
  ok('public cancellation within 5 minutes succeeded')

  // 5. 费用与凭据
  await page.goto(BASE + '/my-settlements', { waitUntil: 'networkidle' })
  await page.getByText('费用与凭据').first().waitFor({ timeout: 10000 })
  await page.locator('.el-table__body tr').first().getByRole('button', { name: '查看详情' }).click()
  await page.locator('.el-dialog', { hasText: '收费明细' }).waitFor({ timeout: 5000 })
  await page.locator('.el-dialog__headerbtn').last().click()
  ok('public settlement detail dialog opens')

  // 6. 显示偏好：切换英文并保存
  await page.goto(BASE + '/preferences', { waitUntil: 'networkidle' })
  await page.getByText('Display preferences', { exact: false }).waitFor({ timeout: 2000 }).catch(() => {})
  await page.getByRole('radio', { name: 'English' }).click({ force: true }).catch(async () => {
    await page.locator('.el-radio-button', { hasText: 'English' }).click()
  })
  await page.getByText('Display preferences').first().waitFor({ timeout: 5000 })
  await page.getByRole('button', { name: 'Save' }).click()
  await waitMessage('Preferences saved')
  ok('language switch and preference save work')
  await page.locator('.el-radio-button', { hasText: '中文' }).click()
  await page.getByText('显示偏好').first().waitFor({ timeout: 5000 })
  await page.getByRole('button', { name: '保存', exact: true }).click()
  await waitMessage('偏好已保存')

  // 7. 员工登录（挂号收费员）
  await page.evaluate(() => sessionStorage.clear())
  await page.goto(BASE + '/staff/login', { waitUntil: 'networkidle' })
  await page.locator('#login-username').waitFor({ timeout: 10000 })
  await page.locator('#login-username').fill('reg01')
  await page.locator('#login-password').fill('Cashier@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL('**/staff/cashier/schedules', { timeout: 10000 })
  await page.getByText('号源查询（窗口端）').waitFor({ timeout: 10000 })
  ok('cashier login redirects to schedule query')

  // 8. 收费：对种子医技申请（已选模拟线上）改选现金并留痕
  await page.goto(BASE + '/staff/cashier/settlements', { waitUntil: 'networkidle' })
  await page.locator('.el-table__body tr').first().waitFor({ timeout: 10000 })
  const ctRow = page.locator('.el-table__body tr', { hasText: 'TO-DEMO-0001' })
  await ctRow.getByRole('button', { name: '收费', exact: true }).click()
  const detailDialog = page.locator('.el-dialog', { hasText: '收费明细' })
  await detailDialog.getByRole('button', { name: '收费', exact: true }).click()
  const payDialog = page.locator('.el-dialog', { hasText: '确认收费' })
  await payDialog.waitFor({ timeout: 5000 })
  await payDialog.locator('.el-radio-button', { hasText: '模拟现金' }).click()
  await payDialog.locator('textarea').fill('患者要求改为现金支付')
  await payDialog.locator('.el-checkbox').click()
  await payDialog.locator('.el-dialog__footer').getByRole('button', { name: '确认', exact: true }).click()
  await waitMessage('收费成功')
  ok('cashier payment with confirmed method change succeeded')
  await page.screenshot({ path: path.join(shotsDir, 'cashier-settlement-paid.png'), fullPage: false })

  // 9. 退费：血常规尚未开始执行，需勾选告知
  await page.goto(BASE + '/staff/cashier/refunds', { waitUntil: 'networkidle' })
  await page.locator('.el-table__body tr').first().waitFor({ timeout: 10000 })
  const labRow = page.locator('.el-table__body tr', { hasText: 'TO-DEMO-0002' })
  await labRow.getByRole('button', { name: '退费', exact: true }).click()
  const refundDialog = page.locator('.el-dialog', { hasText: '确认退费' })
  await refundDialog.waitFor({ timeout: 5000 })
  await refundDialog.locator('.el-checkbox').click()
  await refundDialog.locator('textarea').fill('患者取消检查')
  await refundDialog.locator('.el-dialog__footer').getByRole('button', { name: '退费', exact: true }).click()
  await waitMessage('退费成功')
  ok('tech order refund with notice confirmation succeeded')
  await refundDialog.getByRole('button', { name: '关闭', exact: true }).click()
  await refundDialog.waitFor({ state: 'hidden', timeout: 5000 })

  // 10. 已发药处方按退药单联动退费
  await page.locator('.el-table__body tr', { hasText: 'RX-DEMO-0003' }).getByRole('button', { name: '退费', exact: true }).click()
  const roDialog = page.locator('.el-dialog', { hasText: '确认退费' })
  await roDialog.waitFor({ timeout: 5000 })
  await roDialog.getByText('药房已核收退药并回补库存').waitFor({ timeout: 3000 })
  await roDialog.locator('textarea').fill('退药退费')
  await roDialog.locator('.el-dialog__footer').getByRole('button', { name: '按退药单完成退药退费' }).click()
  await waitMessage('退费成功')
  ok('dispensed prescription refund via return order succeeded')

  // 11. ROOT 登录与管理页
  await page.evaluate(() => sessionStorage.clear())
  await page.goto(BASE + '/staff/login', { waitUntil: 'networkidle' })
  await page.locator('#login-username').waitFor({ timeout: 10000 })
  await page.locator('#login-username').fill('root')
  await page.locator('#login-password').fill('Root@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL('**/staff/admin/staff', { timeout: 10000 })
  await page.getByText('员工账号管理').first().waitFor({ timeout: 10000 })
  await page.goto(BASE + '/staff/admin/roles', { waitUntil: 'networkidle' })
  await page.getByText('角色与菜单').first().waitFor({ timeout: 10000 })
  await page.goto(BASE + '/staff/admin/logs', { waitUntil: 'networkidle' })
  await page.getByText('审计日志').first().waitFor({ timeout: 10000 })
  await page.locator('.el-table__body tr').first().waitFor({ timeout: 10000 })
  ok('ROOT staff/roles/logs pages render')

  // 12. 员工退出登录 -> 回到统一登录页（员工页签）
  await page.getByRole('button', { name: '退出登录', exact: true }).click()
  await page.waitForURL('**/login**', { timeout: 10000 })
  await page.locator('#login-username').waitFor({ timeout: 10000 })
  ok('staff logout returns to unified login page')

  if (pageErrors.length) fail('page errors: ' + pageErrors.join(' | '))
  console.log('\nE2E smoke: ALL PASSED')
} catch (e) {
  await page.screenshot({ path: path.join(shotsDir, 'e2e-failure.png'), fullPage: true }).catch(() => {})
  console.error('\nE2E smoke FAILED:', e.message)
  process.exitCode = 1
} finally {
  await browser.close()
}
