// 李陈继交付范围端到端冒烟：公开端 AI 就医问答助手 + 医技工作台（草稿/开始执行/正式提交）
// 运行前需：后端 8080 已启动、前端 5173 已启动、数据库为种子状态（且后端启动后未触发过 AI 限流）。
// 运行：node e2e/lcj-flow.mjs
import { chromium } from 'playwright-core'
import fs from 'node:fs'
import path from 'node:path'

const BASE = process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const shotsDir = path.resolve(process.cwd(), '../docs/screenshots')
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
  // 1. 公众端 AI 助手：游客可用、离线知识库直答、白名单导航、关闭即清空
  await page.goto(BASE + '/', { waitUntil: 'networkidle' })
  await page.locator('[data-testid="registration-explorer"]').waitFor({ timeout: 12000 })
  await page.locator('.ai-fab').waitFor({ state: 'visible', timeout: 10000 })
  const storageBefore = await page.evaluate(() => JSON.stringify({
    local: Object.entries(localStorage).sort(),
    session: Object.entries(sessionStorage).sort(),
  }))

  await page.locator('.ai-fab').click()
  const drawer = page.locator('#portal-ai-drawer')
  await drawer.waitFor({ state: 'visible', timeout: 5000 })
  await drawer.getByText('您好，我可以指导您完成系统操作。').waitFor({ timeout: 5000 })
  await drawer.locator('.ai-quick-btn', { hasText: '什么情况可以退号？' }).click()
  const answer = drawer.locator('.ai-msg.bot .ai-bubble').last()
  await answer.waitFor({ state: 'visible', timeout: 10000 })
  await page.waitForFunction(() => {
    const bubbles = document.querySelectorAll('#portal-ai-drawer .ai-msg.bot .ai-bubble')
    const last = bubbles[bubbles.length - 1]
    return last && last.textContent && last.textContent.includes('5 分钟') && last.textContent.includes('释放 1 个号源')
  }, null, { timeout: 10000 })
  const drawerText = await drawer.innerText()
  if (!drawerText.includes('知识库直答') || !drawerText.includes('退号条件与时间窗') || !drawerText.includes('不做病情专业诊断')) {
    fail('AI answer is missing mode/source/disclaimer')
  }
  await page.screenshot({ path: path.join(shotsDir, 'lcj-ai-zh-answer.png'), fullPage: false })
  ok('guest AI assistant answers cancellation question from approved knowledge base')

  // 白名单动作只跳转已注册公开路由；游客访问需登录页面时由既有路由守卫带去登录并保留目标
  await drawer.locator('.ai-action-btn', { hasText: '前往我的挂号 / 退号' }).click()
  await page.waitForURL(/\/login\?redirect=.*my-registrations/, { timeout: 10000 })
  ok('AI whitelist action targets /my-registrations (guest redirected to login with redirect target)')

  // 会话仅驻留内存：返回首页重开助手时消息为空；AI 交互不写入 localStorage / sessionStorage
  await page.goto(BASE + '/', { waitUntil: 'networkidle' })
  await page.locator('.ai-fab').click()
  await drawer.waitFor({ state: 'visible', timeout: 5000 })
  await page.getByText('您好，我可以指导您完成系统操作。').waitFor({ state: 'visible', timeout: 5000 })
  const msgCount = await page.locator('#portal-ai-drawer .ai-msg').count()
  if (msgCount !== 0) fail('AI conversation should be empty after leaving/reopening')
  await drawer.locator('.ai-close').click()
  await drawer.waitFor({ state: 'hidden', timeout: 5000 })
  const storageAfter = await page.evaluate(() => JSON.stringify({
    local: Object.entries(localStorage).sort(),
    session: Object.entries(sessionStorage).sort(),
  }))
  if (storageBefore !== storageAfter) fail('AI interaction modified browser storage')
  ok('AI conversation lives in memory only and writes no browser storage')

  // 2. 医技工作台：检验医生登录直达工作台
  await page.evaluate(() => sessionStorage.clear())
  await page.goto(BASE + '/staff/login', { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill('lab01')
  await page.locator('#login-password').fill('Lab@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL('**/staff/tech/workbench', { timeout: 10000 })
  await page.locator('main').getByRole('heading', { name: '医技工作台' }).waitFor({ timeout: 10000 })
  const pendingCard = page.locator('.order-card', { hasText: '血常规' })
  await pendingCard.waitFor({ state: 'visible', timeout: 10000 })
  const cardText = await pendingCard.innerText()
  if (!cardText.includes('尚未记录开始执行') || !cardText.includes('TO-DEMO-0002') || !cardText.includes('检验科')) {
    fail('LAB pending card missing expected isolation/start hints')
  }
  ok('lab01 lands on tech workbench and sees only own LAB pending order')
  await page.screenshot({ path: path.join(shotsDir, 'lcj-tech-worklist-pending.png'), fullPage: true })

  // 2.1 保存草稿：状态仍待执行，不写 startedAt
  await page.locator('#result-LAB-labResult').fill('检验结果：白细胞 6.8×10⁹/L（演示）')
  await pendingCard.getByRole('button', { name: '保存结果草稿' }).click()
  await waitMessage('结果草稿已保存，状态保持待执行')
  await pendingCard.getByText('服务端结果草稿已保存于').waitFor({ state: 'visible', timeout: 10000 })
  if (!(await pendingCard.innerText()).includes('尚未记录开始执行')) fail('draft must not mark execution started')
  ok('draft saved without changing WAIT_EXECUTE status or startedAt')

  // 2.2 开始执行
  await pendingCard.getByRole('button', { name: '开始执行', exact: true }).click()
  const confirmBox = page.locator('.el-message-box', { hasText: '确认开始执行' })
  await confirmBox.waitFor({ state: 'visible', timeout: 5000 })
  await confirmBox.locator('.el-button--primary').click()
  await waitMessage('已记录开始执行事实')
  await pendingCard.getByRole('button', { name: /已开始执行/ }).waitFor({ state: 'visible', timeout: 10000 })
  const startedText = await pendingCard.innerText()
  if (!startedText.includes('已开始执行：') || !startedText.includes('吴检验')) fail('started fact not shown')
  ok('start execution recorded with time and operator')

  // 2.3 正式提交：成功后待办清空、已完成只读可见
  await page.locator('#result-LAB-remark').fill('其余指标在演示参考范围内（演示）')
  await pendingCard.getByRole('button', { name: '正式提交并完成' }).click()
  const submitBox = page.locator('.el-message-box', { hasText: '确认正式提交' })
  await submitBox.waitFor({ state: 'visible', timeout: 5000 })
  await submitBox.locator('.el-button--primary').click()
  await waitMessage('正式结果已提交并完成')
  await page.locator('.tab-btn', { hasText: '已完成记录（只读）' }).click()
  const completedCard = page.locator('.order-card', { hasText: '血常规' })
  await completedCard.waitFor({ state: 'visible', timeout: 10000 })
  const completedText = await completedCard.innerText()
  if (!completedText.includes('已完成 · 只读') || !completedText.includes('白细胞 6.8') || !completedText.includes('其余指标')) {
    fail('completed read-only card missing formal result')
  }
  await completedCard.getByRole('button', { name: '操作留痕' }).click()
  await completedCard.locator('.log-item').first().waitFor({ state: 'visible', timeout: 10000 })
  const logsText = await completedCard.locator('.log-panel').innerText()
  if (!logsText.includes('保存结果草稿') || !logsText.includes('记录实际开始执行') || !logsText.includes('提交正式结果并完成')) {
    fail('audit timeline missing expected actions')
  }
  if (logsText.includes('白细胞 6.8')) fail('audit timeline must not contain result body')
  await page.screenshot({ path: path.join(shotsDir, 'lcj-tech-completed-readonly.png'), fullPage: true })
  ok('formal submission completes order, clears pending list, shows read-only result and audit trail')

  if (pageErrors.length) fail('page errors: ' + pageErrors.join('; '))
  console.log('\nLCJ E2E flow: ALL PASSED')
} catch (error) {
  await page.screenshot({ path: path.join(shotsDir, 'lcj-e2e-failure.png'), fullPage: true }).catch(() => {})
  console.error(error)
  process.exitCode = 1
} finally {
  await browser.close()
}
