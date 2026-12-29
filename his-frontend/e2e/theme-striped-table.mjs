// 深色主题斑马纹回归：确保 Element Plus stripe 行不会回退到浅色 #fafafa，hover 前后均为深色可读背景。
// 仅读取排班表，不修改业务数据。前置：后端8080、前端5173已启动、MySQL已运行（staff登录不写业务数据）。
// 运行：CHROME_PATH=... node e2e/theme-striped-table.mjs；FTC_SCREENSHOT_DIR可选。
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
const shotDir = process.env.FTC_SCREENSHOT_DIR ? path.resolve(process.env.FTC_SCREENSHOT_DIR) : null
if (shotDir) fs.mkdirSync(shotDir, { recursive: true })
let passed = 0
function ok(message) { passed += 1; console.log(`PASS ${String(passed).padStart(2, '0')}: ${message}`) }
function assert(condition, message) { if (!condition) throw new Error(message) }
function parseRgb(value) {
  const m = value.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/)
  if (!m) throw new Error(`无法解析颜色: ${value}`)
  return { r: Number(m[1]), g: Number(m[2]), b: Number(m[3]), a: m[4] === undefined ? 1 : Number(m[4]) }
}
function darkEnough(color, label) {
  const c = parseRgb(color)
  assert(c.a > 0.9 && c.r < 90 && c.g < 100 && c.b < 110, `${label}应为深色不透明背景，实际 ${color}`)
  return c
}
async function makeContext(browser, theme) {
  const context = await browser.newContext({ viewport: { width: 1600, height: 960 } })
  await context.addInitScript((theme) => {
    localStorage.setItem('his.portal.preferences.v1', JSON.stringify({ language: 'zh-CN', theme, fontSize: 'large', elderlyMode: false }))
  }, theme)
  return context
}
async function loginCashier(page) {
  await page.goto(`${BASE}/staff/login`, { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill('reg01')
  await page.locator('#login-password').fill('Cashier@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL('**/staff/cashier/schedules', { timeout: 10000 })
  await page.locator('.el-table__body tbody tr').first().waitFor({ timeout: 10000 })
  await page.waitForTimeout(800) // 等登录成功toast消失，避免截图/鼠标被遮挡
  await page.mouse.move(10, 10)
}
async function rowBackgrounds(page) {
  return page.evaluate(() => {
    const tableBg = getComputedStyle(document.querySelector('.el-table')).backgroundColor
    return {
      tableBg,
      fillLighter: getComputedStyle(document.documentElement).getPropertyValue('--el-fill-color-lighter').trim(),
      rows: Array.from(document.querySelectorAll('.el-table__body tbody tr')).slice(0, 6).map((row) => {
        const td = row.cells[0]
        let bg = getComputedStyle(td).backgroundColor
        // 普通行 td 透明，实际显示的是 table 的底色；折算成有效背景便于比较。
        if (parseRgba(bg).a < 0.9) bg = tableBg
        return { striped: row.classList.contains('el-table__row--striped'), bg }
      }),
    }
    function parseRgba(value) {
      const m = value.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/)
      return { a: m && m[4] !== undefined ? Number(m[4]) : 1 }
    }
  })
}
const browser = await chromium.launch({ executablePath, headless: true })
const pageErrors = []
try {
  // 1. 原始BUG页面：收费员号源查询，深色主题 + stripe。
  const dark = await makeContext(browser, 'dark')
  const page = await dark.newPage()
  page.on('pageerror', (error) => pageErrors.push(error.message))
  await loginCashier(page)
  assert(await page.evaluate(() => document.documentElement.dataset.theme) === 'dark', '主题未切到dark')
  const beforeHover = await rowBackgrounds(page)
  assert(beforeHover.fillLighter === '#182f3b', `--el-fill-color-lighter未映射到深色surface-2: ${beforeHover.fillLighter}`)
  const striped = beforeHover.rows.filter((row) => row.striped)
  const normal = beforeHover.rows.filter((row) => !row.striped)
  assert(striped.length >= 3 && normal.length >= 3, '排班表斑马行/普通行数量不足，无法验证')
  const normalBg = darkEnough(normal[0].bg, '普通行')
  for (const row of striped) { const c = darkEnough(row.bg, '深色斑马行'); assert(c.r !== normalBg.r || c.g !== normalBg.g || c.b !== normalBg.b, '斑马行与普通行颜色无区分') }
  ok(`深色号源表：普通行${normal[0].bg}，斑马行${striped[0].bg}，均为深色且可区分，无#fafafa白条`)
  if (shotDir) await page.screenshot({ path: path.join(shotDir, '修复后-号源查询-深色.png'), fullPage: true })

  // 2. 悬停在斑马行：Element的hover高亮仍需生效，颜色应为深色hover而非白->黑闪烁。
  const target = page.locator('.el-table__body tbody tr.el-table__row--striped').first()
  const box = await target.boundingBox()
  assert(box, '找不到斑马行位置')
  await page.mouse.move(box.x + 500, box.y + box.height / 2)
  await page.waitForTimeout(500)
  const hovered = await rowBackgrounds(page)
  const stripedIndex = hovered.rows.findIndex((row) => row.striped)
  const hoverBg = hovered.rows[stripedIndex].bg
  const hoverColor = darkEnough(hoverBg, '深色斑马行hover')
  assert(hoverBg !== striped[0].bg && (hoverColor.r !== 250 || hoverColor.g !== 250 || hoverColor.b !== 250), `hover未产生有效的深色高亮: ${hoverBg}`)
  assert(pageErrors.length === 0, `页面异常: ${pageErrors.join(' | ')}`)
  ok(`深色斑马行hover：${striped[0].bg}→${hoverBg}，不再由白条变深，全程深色可读`)
  if (shotDir) await page.screenshot({ path: path.join(shotDir, '修复后-号源查询-深色-hover.png'), fullPage: true })
  await dark.close()

  // 3. 公共端旧挂号全表已删除；改在公众“就诊人”页验证同一全局stripe修复，并实际用偏好API设深色。
  const publicDark = await makeContext(browser, 'dark')
  const home = await publicDark.newPage()
  await home.goto(`${BASE}/login`, { waitUntil: 'networkidle' })
  await home.locator('#login-username').fill('public01')
  await home.locator('#login-password').fill('Patient@2026')
  await home.locator('#login-submit').click()
  await home.waitForURL(`${BASE}/`, { timeout: 12000 })
  await home.evaluate(async () => {
    const token = sessionStorage.getItem('his.public.token')
    const response = await fetch('/api/public/me/preferences', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
      body: JSON.stringify({ language: 'zh-CN', theme: 'dark', fontSize: 'large', elderlyMode: false }),
    })
    if (!response.ok) throw new Error('failed to save dark preference')
  })
  await home.reload({ waitUntil: 'networkidle' })
  await home.goto(`${BASE}/patients`, { waitUntil: 'networkidle' })
  await home.locator('.el-table__body tbody tr').first().waitFor({ timeout: 10000 })
  const publicRows = await rowBackgrounds(home)
  const publicStriped = publicRows.rows.filter((row) => row.striped)
  assert(await home.evaluate(() => document.documentElement.dataset.theme) === 'dark', '公众端深色偏好未实际生效')
  assert(publicStriped.length >= 1 && publicRows.rows.length >= 2, '公众就诊人表未找到斑马行')
  for (const row of publicStriped) darkEnough(row.bg, '公众端深色斑马行')
  ok(`公共端就诊人页深色斑马行${publicStriped[0].bg}，全局stripe页面同步修复（原公众排班表已删除）`)
  await home.evaluate(async () => {
    const token = sessionStorage.getItem('his.public.token')
    await fetch('/api/public/me/preferences', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
      body: JSON.stringify({ language: 'zh-CN', theme: 'light', fontSize: 'standard', elderlyMode: false }),
    })
  })
  await publicDark.close()

  // 4. 浅色保持原设计#fafafa，不因深色修复被误改。
  const light = await makeContext(browser, 'light')
  const lightPage = await light.newPage()
  await loginCashier(lightPage)
  const lightRows = await rowBackgrounds(lightPage)
  const lightStriped = lightRows.rows.find((row) => row.striped)
  assert(lightStriped && lightStriped.bg === 'rgb(250, 250, 250)', `浅色斑马纹应保持#fafafa，实际${lightStriped?.bg}`)
  ok('浅色号源表斑马纹仍为rgb(250,250,250)，原视觉未被深色修复改变')
  await light.close()
  console.log(`\nTHEME STRIPED TABLE: ${passed} checks passed; no page errors`)
} catch (error) {
  console.error(error)
  process.exitCode = 1
} finally {
  await browser.close()
}
