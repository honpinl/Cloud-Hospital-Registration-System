// 成都真实医院参考（方案A试点）E2E：列表/定位/等级筛选、科室列表、真实/未公开位置指引弹窗
// 前置：种子数据库已应用 004_real_hospital_directory，后端与前端已启动。
// 运行：node e2e/real-hospitals.mjs
import { chromium } from 'playwright-core'

const BASE = process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
let passed = 0
const errors = []
function ok(msg) { passed++; console.log(`PASS ${String(passed).padStart(2, '0')}: ${msg}`) }
function assert(c, m) { if (!c) throw new Error(m) }
function attach(page, tag) {
  page.on('pageerror', (e) => errors.push(`${tag} pageerror: ${e.message}`))
  page.on('console', (m) => { if (m.type() === 'error') errors.push(`${tag} console.error: ${m.text()}`) })
}
const pathOf = (u) => new URL(u).pathname
const text = async (loc) => (await loc.innerText()).trim()
const cardIds = async (page) => page.locator('[data-testid^="real-hospital-card-"]').evaluateAll((els) => els.map((el) => el.getAttribute('data-testid')))

const browser = await chromium.launch({ executablePath: CHROME, headless: true })
try {
  // 1. 列表 / 定位 / 等级筛选 / 声明
  {
    const ctx = await browser.newContext({
      viewport: { width: 1500, height: 1150 },
      geolocation: { latitude: 30.6686, longitude: 104.0736 },
      permissions: ['geolocation']
    })
    const page = await ctx.newPage(); attach(page, 'A')
    await page.goto(BASE + '/real-hospitals', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="real-distance-text"]').first().waitFor({ state: 'visible', timeout: 12000 })
    assert((await cardIds(page)).length === 6, 'expected 6 real hospital cards, got ' + (await cardIds(page)))
    assert((await text(page.locator('[data-testid="real-hospital-card-3"]'))).includes('成都市第三人民医院'), 'CD3 card missing')
    assert((await page.locator('[data-testid="real-hospital-card-3"] [data-testid="real-nearest-badge"]').count()) === 1, 'CD3 should be nearest for geolocation near CD3')
    assert((await text(page.locator('[data-testid="real-hospitals-disclaimer"]'))).includes('不代表医院官方挂号信息'), 'disclaimer missing')
    assert((await text(page.locator('[data-testid="real-hospital-card-1"]'))).includes('37 个官方公开科室'), 'Huaxi dept count missing')
    assert((await text(page.locator('[data-testid="real-hospital-card-6"]'))).includes('二级甲等'), 'SC5 grade secondary A missing')
    ok('真实医院列表加载 6 家（5 三甲 + 1 二甲）并展示科室数/免责声明；定位市三附近后市三排第一并标记最近')

    await page.locator('[data-testid="real-grade-SECONDARY_A"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 1)
    assert((await cardIds(page)).join(',') === 'real-hospital-card-6', 'secondary A filter should show only SC5')
    await page.locator('[data-testid="real-grade-TERTIARY_A"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 5)
    await page.locator('[data-testid="real-grade-ALL"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 6)
    ok('等级筛选正常：三甲 5 家、二甲 1 家（四川省第五人民医院）、全部 6 家')

    await page.locator('[data-testid="real-hospital-card-3"]').click()
    await page.waitForURL((u) => pathOf(u) === '/real-hospitals/3', { timeout: 8000 })
    await page.locator('[data-testid="real-hospital-detail-name"]').waitFor({ state: 'visible', timeout: 8000 })
    assert((await text(page.locator('[data-testid="real-hospital-detail-name"]'))).includes('成都市第三人民医院'), 'detail title mismatch')
    assert((await page.locator('[data-testid="real-departments-section"] .dept-card').count()) === 29, 'CD3 should list 29 departments')
    assert((await page.locator('[data-testid="real-source-link"]').getAttribute('href')).includes('cd3hospital.com'), 'CD3 source link missing')
    ok('进入市三医院详情：29 个官方科室、来源链接与免责声明正确展示')

    const search = page.locator('input[data-testid="real-dept-search"], [data-testid="real-dept-search"] input').first()
    await search.fill('眼科')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 1)
    await page.locator('[data-testid="real-departments-section"] .dept-card button').click()
    const guide = page.locator('[data-testid="real-guide-dialog"]')
    await guide.waitFor({ state: 'visible', timeout: 5000 })
    const guideText = await text(guide)
    assert((await text(guide.locator('[data-testid="guide-building"]'))).includes('3号楼'), 'guide building should be 3号楼')
    assert((await text(guide.locator('[data-testid="guide-floor"]'))).includes('1层'), 'guide floor should be 1层')
    assert((await text(guide.locator('[data-testid="guide-area"]'))).includes('眼科门诊'), 'guide area should be 眼科门诊')
    assert((await text(guide.locator('[data-testid="guide-note"]'))).includes('3号楼一楼'), 'guide note should include official detail')
    assert(guideText.includes('采集日期') && guideText.includes('不代表医院官方挂号信息'), 'guide disclaimer/source missing')
    assert((await guide.locator('[data-testid="guide-steps"] li').count()) === 3, 'published location should have 3 steps')
    assert((await text(guide.locator('[data-testid="guide-steps"]'))).includes('3号楼') && (await text(guide.locator('[data-testid="guide-steps"]'))).includes('眼科门诊'), 'steps should mention building and department')
    ok('科室搜索“眼科”打开位置指引弹窗：真实展示 3号楼 / 1层 / 眼科门诊 / 官方说明 / 3 步路线 / 来源与免责声明')
    await page.locator('.real-guide-dialog .el-dialog__headerbtn, .real-guide-dialog .el-dialog__header .el-dialog__headerbtn').first().click().catch(async () => {
      await page.getByRole('button', { name: '关闭' }).click()
    })
    await guide.waitFor({ state: 'hidden', timeout: 5000 })
    await ctx.close()
  }

  // 2. 未公开位置的科室：不编造房号，显示官网未公开与现场咨询指引
  {
    const ctx = await browser.newContext({ viewport: { width: 1500, height: 1150 } })
    const page = await ctx.newPage(); attach(page, 'B')
    await page.goto(BASE + '/real-hospitals/4', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="real-hospital-detail-name"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await text(page.locator('[data-testid="real-hospital-detail-name"]'))).includes('成都市第二人民医院'), 'CD2 detail mismatch')
    const search = page.locator('input[data-testid="real-dept-search"], [data-testid="real-dept-search"] input').first()
    await search.fill('国际医疗部')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 1)
    await page.locator('[data-testid="real-departments-section"] .dept-card button').click()
    let guide = page.locator('[data-testid="real-guide-dialog"]')
    await guide.waitFor({ state: 'visible', timeout: 5000 })
    assert((await text(guide.locator('[data-testid="guide-building"]'))).includes('龙潭院区第一住院大楼'), 'CD2 international medical dept building mismatch')
    assert((await text(guide.locator('[data-testid="guide-floor"]'))).includes('19层'), 'CD2 international medical dept floor mismatch')
    await page.getByRole('button', { name: '关闭' }).click()
    await guide.waitFor({ state: 'hidden', timeout: 5000 })
    await search.fill('心血管内科')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 1)
    await page.locator('[data-testid="real-departments-section"] .dept-card button').click()
    guide = page.locator('[data-testid="real-guide-dialog"]')
    await guide.waitFor({ state: 'visible', timeout: 5000 })
    const gb = await text(guide.locator('[data-testid="guide-building"]'))
    const gf = await text(guide.locator('[data-testid="guide-floor"]'))
    const gn = await text(guide.locator('[data-testid="guide-note"]'))
    assert(gb.includes('官网未公开') && gf.includes('官网未公开'), 'unpublished fields should show 官网未公开: ' + gb + ' / ' + gf)
    assert(gn.includes('未公开') && !/\d{3}诊室/.test(gn), 'unpublished note should not invent room number: ' + gn)
    assert((await guide.locator('[data-testid="guide-steps"] li').count()) === 1, 'unpublished location should show fallback guidance only')
    assert((await text(guide.locator('[data-testid="guide-steps"]'))).includes('综合服务台'), 'fallback guidance should direct to service desk')
    ok('位置未公开的科室（市二心血管内科）弹窗明确标注“官网未公开”，不编造房号，仅给出综合服务台/分诊台现场指引')
    await ctx.close()
  }

  // 3. 华西 37 科室 + 未公开位置提示；入口/跨页链接
  {
    const ctx = await browser.newContext({ viewport: { width: 1500, height: 1150 } })
    const page = await ctx.newPage(); attach(page, 'C')
    await page.goto(BASE + '/real-hospitals/1', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="real-hospital-detail-name"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await page.locator('[data-testid="real-departments-section"] .dept-card').count()) === 37, 'Huaxi should list 37 departments')
    assert((await text(page.locator('[data-testid="real-departments-section"] .dept-card').first())).includes('官网未公开固定位置'), 'Huaxi dept should mark location unpublished')
    await page.goto(BASE + '/', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="home-real-hospitals"]').waitFor({ state: 'visible', timeout: 8000 })
    await page.locator('[data-testid="home-real-hospitals"]').click()
    await page.waitForURL((u) => pathOf(u) === '/real-hospitals', { timeout: 8000 })
    await page.locator('[data-testid="real-hospitals-page"]').waitFor({ state: 'visible', timeout: 8000 })
    await page.goto(BASE + '/hospitals', { waitUntil: 'networkidle' })
    await page.waitForURL((u) => pathOf(u) === '/real-hospitals', { timeout: 8000 })
    assert((await text(page.locator('header .portal-nav .nav-link.active'))).includes('真实医院'), 'nav item should be active')
    await page.goto(BASE + '/', { waitUntil: 'networkidle' })
    assert((await text(page.locator('[data-testid="home-simulation-notice"]'))).includes('不对应任何真实医院'), 'home should clearly mark simulated booking as fictional')
    assert((await page.locator('[data-testid="home-campus-banner"]').count()) === 0, 'fictional campus banner must be removed from home')
    ok('华西医院 37 个官方科室正确展示未公开提示；首页真实医院入口正常，/hospitals 已重定向到真实医院，首页明示模拟挂号不对应真实医院且无虚构院区条')
    await ctx.close()
  }

  assert(errors.length === 0, 'browser errors: ' + errors.join(' | '))
  ok('真实医院列表/详情/位置指引全流程无未捕获页面异常或 console.error')
  console.log(`\nCHENGDU REAL HOSPITAL REFERENCE UI: ${passed} checks passed`)
  await browser.close()
  process.exit(0)
} catch (e) {
  console.error('\nCHENGDU REAL HOSPITAL REFERENCE UI FAILED:', e.message)
  if (errors.length) console.error(errors.join('\n'))
  await browser.close().catch(() => {})
  process.exit(1)
}
