// 深色语义面与字号偏好回归（真实Edge，读取真实指引弹窗）：
// 1) 深色弹窗警告/规则块为深底高对比，无浅色回退；四类Element alert底色均暗。
// 2) 标准/大/特大下保存真实公众偏好后，弹窗内alert/描述/规则块/提示/步骤字号均增大，正文基准16→18→20。
// 前置：后端8080+Vite5173，his_cloud官方种子（public01有一条可供查看指引的挂号）。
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
const shotDir = process.env.UI_PREF_SCREENSHOT_DIR ? path.resolve(process.env.UI_PREF_SCREENSHOT_DIR) : null
if (shotDir) fs.mkdirSync(shotDir, { recursive: true })
let passed = 0
const errors = []
function ok(message) { passed += 1; console.log(`PASS ${String(passed).padStart(2, '0')}: ${message}`) }
function assert(condition, message) { if (!condition) throw new Error(message) }
function rgb(value) {
  if (/^#[0-9a-fA-F]{6}$/.test(value)) return [1, 3, 5].map((start) => parseInt(value.slice(start, start + 2), 16))
  const m = value.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/)
  if (!m) throw new Error(`无法解析颜色: ${value}`)
  return [Number(m[1]), Number(m[2]), Number(m[3])]
}
function luminance(value) {
  const parts = rgb(value).map((c) => { c /= 255; return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4 })
  return 0.2126 * parts[0] + 0.7152 * parts[1] + 0.0722 * parts[2]
}
function contrast(foreground, background) {
  const a = luminance(foreground); const b = luminance(background)
  return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)
}

const browser = await chromium.launch({ executablePath, headless: true })
const context = await browser.newContext({ viewport: { width: 1440, height: 1000 } })
const page = await context.newPage()
page.on('pageerror', (e) => errors.push(e.message))
page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()) })
async function savePrefs(prefs) {
  const status = await page.evaluate(async (prefs) => {
    const token = sessionStorage.getItem('his.public.token')
    const response = await fetch('/api/public/me/preferences', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
      body: JSON.stringify(prefs),
    })
    return response.status
  }, prefs)
  assert(status === 200, `保存真实偏好失败: HTTP ${status}`)
}
const measurements = []
try {
  await page.goto(BASE + '/login', { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill('public01')
  await page.locator('#login-password').fill('Patient@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL(BASE + '/', { timeout: 12000 })
  assert(await page.locator('.el-table').count() === 0, '公众挂号旧全表仍在，整改前置不成立')

  for (const size of ['standard', 'large', 'extra_large']) {
    await savePrefs({ language: 'zh-CN', theme: 'dark', fontSize: size, elderlyMode: false })
    await page.goto(BASE + '/my-registrations', { waitUntil: 'networkidle' })
    // 偏好由服务端加载后再进页面；等待根节点反映已保存偏好。
    await page.waitForFunction((size) => document.documentElement.dataset.fontSize === size && document.documentElement.dataset.theme === 'dark', size)
    await page.locator('.el-table__body tbody tr').first().getByRole('button', { name: '查看指引' }).click()
    const dialog = page.locator('[data-testid="visit-guide-dialog"]')
    await dialog.locator('.rule-box').waitFor({ timeout: 8000 })
    await page.waitForTimeout(450) // 等对话框入场动画结束，截图才代表稳定样式
    const m = await dialog.evaluate((root) => {
      const pick = (sel) => {
        const el = root.querySelector(sel)
        if (!el) return null
        const c = getComputedStyle(el)
        return { bg: c.backgroundColor, color: c.color, fontSize: c.fontSize, borderLeftColor: c.borderLeftColor, borderLeftWidth: c.borderLeftWidth, overflow: el.scrollWidth > el.clientWidth + 1 }
      }
      const css = getComputedStyle(document.documentElement)
      const dlg = root.closest('.el-dialog')
      return {
        theme: document.documentElement.dataset.theme,
        fontPref: document.documentElement.dataset.fontSize,
        bodyFont: getComputedStyle(document.body).fontSize,
        dialogFont: getComputedStyle(dlg).fontSize,
        dialogOverflow: dlg.scrollWidth > dlg.clientWidth + 1,
        alert: pick('.el-alert--warning'),
        alertTitle: pick('.el-alert--warning .el-alert__title'),
        rule: pick('.rule-box'),
        description: pick('.el-descriptions__body .el-descriptions__table .el-descriptions__cell'),
        hint: pick('.hint'),
        step: pick('.guide-steps li'),
        tokens: {
          warning: css.getPropertyValue('--el-color-warning-light-9').trim(),
          info: css.getPropertyValue('--el-color-info-light-9').trim(),
          success: css.getPropertyValue('--el-color-success-light-9').trim(),
          error: css.getPropertyValue('--el-color-error-light-9').trim(),
        },
      }
    })
    assert(m.theme === 'dark' && m.fontPref === size, `真实偏好未应用到页面: ${m.theme}/${m.fontPref}`)
    assert(m.alert && m.alertTitle && m.rule && m.description && m.hint && m.step, `${size}: 弹窗关键区域缺失`)
    // 深色语义面：全部为暗底，无旧Element默认亮底；文字对比度达到WCAG AA正文阈值。
    assert(luminance(m.alert.bg) < 0.08, `${size}: alert警告条背景仍过亮 ${m.alert.bg}`)
    assert(luminance(m.rule.bg) < 0.08, `${size}: rule-box背景仍过亮 ${m.rule.bg}`)
    assert(contrast(m.alertTitle.color, m.alert.bg) >= 4.5, `${size}: 警告文字对比度不足 ${contrast(m.alertTitle.color, m.alert.bg).toFixed(2)} (${m.alertTitle.color} on ${m.alert.bg})`)
    assert(contrast(m.rule.color, m.rule.bg) >= 4.5, `${size}: 规则块文字对比度不足 ${contrast(m.rule.color, m.rule.bg).toFixed(2)}`)
    assert(m.rule.borderLeftWidth === '4px', `${size}: 规则块左侧警示边未生效 ${m.rule.borderLeftWidth}`)
    for (const type of ['warning', 'info', 'success', 'error']) {
      assert(luminance(m.tokens[type]) < 0.08, `${size}: ${type} Element暗色底仍过亮 ${m.tokens[type]}`)
    }
    assert(!m.dialogOverflow && !m.alert.overflow && !m.rule.overflow, `${size}: 弹窗/提示块出现横向溢出`)
    if (size === 'standard') {
      ok(`深色修正：警告条${m.alert.bg}配${m.alertTitle.color}，对比${contrast(m.alertTitle.color, m.alert.bg).toFixed(2)}:1；原亮米底rgb(253,246,236)已消失`)
      ok(`深色语义面：警告条/规则块${m.rule.bg}均为深底；warning/info/success/error四类Element底色均暗，规则块改为4px警示左边`)
    }
    measurements.push(m)
    if (shotDir) await page.screenshot({ path: path.join(shotDir, `ui-pref-dark-${size}.png`), fullPage: true })
    await page.locator('.el-dialog__headerbtn').click()
    await page.locator('.el-dialog').waitFor({ state: 'hidden', timeout: 5000 })
  }

  const expectedBody = ['16px', '18px', '20px']
  const fields = [['alertTitle', '警告标题'], ['rule', '规则块正文'], ['description', '指引描述字段'], ['hint', '底部说明'], ['step', '路线步骤']]
  for (let i = 0; i < measurements.length; i++) {
    assert(measurements[i].bodyFont === expectedBody[i] && measurements[i].dialogFont === expectedBody[i], `${measurements[i].fontPref}: 正文字号未按16/18/20变化 ${measurements[i].bodyFont}/${measurements[i].dialogFont}`)
  }
  for (const [key, label] of fields) {
    const sizes = measurements.map((m) => [m[key].fontSize])
    const pairs = sizes.map((x) => parseFloat(x[0]))
    assert(pairs[0] < pairs[1] && pairs[1] < pairs[2], `${label}字号未随标准/大/特大递增: ${sizes.join(' → ')}`)
  }
  ok(`字号偏好真实生效：正文16→18→20；警告标题${measurements.map((m) => m.alertTitle.fontSize).join('→')}；规则块${measurements.map((m) => m.rule.fontSize).join('→')}`)
  ok(`描述字段${measurements.map((m) => m.description.fontSize).join('→')}、底部说明${measurements.map((m) => m.hint.fontSize).join('→')}、路线步骤${measurements.map((m) => m.step.fontSize).join('→')}均递增且特大模式无横向溢出`)
  assert(errors.length === 0, '浏览器异常：' + errors.join(' | '))
  ok('三种真实偏好下无未捕获页面异常/console.error')
  console.log(`\nUI DARK + FONT PREFERENCES: ${passed} checks passed`)
} catch (error) {
  console.error('\nUI DARK + FONT PREFERENCES FAILED:', error.message)
  process.exitCode = 1
  if (shotDir) await page.screenshot({ path: path.join(shotDir, 'ui-pref-failure.png'), fullPage: true }).catch(() => {})
} finally {
  // 恢复服务端偏好，避免诊断/回归污染演示账号；数据库最终另用官方init复位。
  await savePrefs({ language: 'zh-CN', theme: 'light', fontSize: 'standard', elderlyMode: false }).catch(() => {})
  await browser.close()
}
