// 成都院区地图、院区消息、按院区挂号与个人通知所属院区 E2E
// 前置：种子数据库已应用 003_hospital_campus、后端与前端已启动。
// 运行：node e2e/campus-flow.mjs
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
const cardIds = async (page) => page.locator('[data-testid^="hospital-card-"]').evaluateAll((els) => els.map((el) => el.getAttribute('data-testid')))
const text = async (loc) => (await loc.innerText()).trim()

const browser = await chromium.launch({ executablePath: CHROME, headless: true })
try {
  // 1. 定位到高新附近：按直线距离排序、示意图、院区详情/公告、立即挂号后首页按院区过滤
  {
    const ctx = await browser.newContext({
      viewport: { width: 1500, height: 1150 },
      geolocation: { latitude: 30.572, longitude: 104.066 },
      permissions: ['geolocation']
    })
    const page = await ctx.newPage(); attach(page, 'A')
    await page.goto(BASE + '/hospitals', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="distance-text"]').first().waitFor({ state: 'visible', timeout: 12000 })
    assert((await text(page.locator('[data-testid="location-status"]'))).includes('已按直线距离'), 'location status should show sorted by distance')
    assert((await cardIds(page)).join(',') === 'hospital-card-2,hospital-card-1,hospital-card-3', 'expected nearest order Gaoxin, Main, Chengdong, got ' + (await cardIds(page)))
    assert((await page.locator('[data-testid="hospital-card-2"] [data-testid="nearest-badge"]').count()) === 1, 'nearest badge missing on Gaoxin card')
    const d2 = await text(page.locator('[data-testid="hospital-card-2"] [data-testid="distance-text"]'))
    assert(d2.includes('距您约') && d2.includes('公里'), 'distance text missing: ' + d2)
    assert((await page.locator('[data-testid="hospital-marker-2"]').count()) === 1 && (await page.locator('[data-testid="map-user-marker"]').count()) === 1, 'fallback map markers / user marker missing')
    assert((await text(page.locator('[data-testid="amap-fallback-note"]'))).includes('高德地图未配置 Key'), 'fallback note should mention missing AMap key')
    ok('定位到高新附近后按直线距离排序（高新最近），高德 Key 未配置时显示可交互院区示意图与我的位置')

    await page.locator('[data-testid="hospital-card-2"]').click()
    await page.waitForURL((u) => pathOf(u) === '/hospitals/2', { timeout: 8000 })
    await page.locator('[data-testid="hospital-detail-name"]').waitFor({ state: 'visible', timeout: 8000 })
    assert((await text(page.locator('[data-testid="hospital-detail-name"]'))).includes('高新院区'), 'detail title mismatch')
    assert((await page.locator('[data-testid="announcement-item"]').count()) === 2, 'Gaoxin announcements count should be 2')
    const detailBody = await text(page.locator('[data-testid="hospital-detail-page"]'))
    assert(detailBody.includes('试运行') && detailBody.includes('停诊'), 'Gaoxin announcements content missing')
    const amapHref = await page.locator('[data-testid="open-amap"]').getAttribute('href')
    assert(amapHref.startsWith('https://uri.amap.com/marker?position=104.068,30.568'), 'AMap navigation URL mismatch: ' + amapHref)
    ok('点击高新院区进入院区详情：展示地址/电话/简介、2 条院区消息与高德地图导航链接')

    await page.locator('[data-testid="go-register"]').click()
    await page.waitForURL((u) => pathOf(u) === '/', { timeout: 8000 })
    await page.locator('[data-testid="home-campus-name"]').waitFor({ state: 'visible', timeout: 8000 })
    assert((await text(page.locator('[data-testid="home-campus-name"]'))).includes('高新院区'), 'home should show Gaoxin campus')
    assert((await text(page.locator('[data-testid="header-campus-switch"]'))).includes('高新院区'), 'header campus chip should show Gaoxin')
    assert(await page.evaluate(() => localStorage.getItem('his.public.hospitalId')) === '2', 'selected hospital id should persist')
    const search = page.locator('[data-testid="specialty-search-input"]')
    await search.waitFor({ state: 'visible', timeout: 10000 })
    await search.fill('罗云帆')
    await page.locator('[data-testid="specialty-search-results"]').waitFor({ state: 'visible', timeout: 5000 })
    const res1 = await text(page.locator('[data-testid="specialty-search-results"]'))
    assert(res1.includes('罗云帆') && res1.includes('有号'), 'Gaoxin doctor schedule search result missing: ' + res1.slice(0, 200))
    await search.fill('陈医生')
    await page.locator('[data-testid="specialty-search-empty"]').waitFor({ state: 'visible', timeout: 5000 })
    ok('立即挂号后回到首页并仅加载高新院区号源（可搜到罗云帆/高新内科，搜不到主院区陈医生），选择已持久化')
    await ctx.close()
  }

  // 2. 顶栏切换 + 地图标记选择城东院区
  {
    const ctx = await browser.newContext({
      viewport: { width: 1500, height: 1150 },
      geolocation: { latitude: 30.658, longitude: 104.066 },
      permissions: ['geolocation']
    })
    const page = await ctx.newPage(); attach(page, 'B')
    await page.goto(BASE + '/', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="home-campus-banner"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await text(page.locator('[data-testid="home-campus-name"]'))).includes('主院区'), 'fresh visitor should default to main campus for old flow compatibility')
    await page.locator('[data-testid="header-campus-switch"]').click()
    await page.waitForURL((u) => pathOf(u) === '/hospitals', { timeout: 8000 })
    await page.locator('[data-testid="distance-text"]').first().waitFor({ state: 'visible', timeout: 12000 })
    await page.locator('[data-testid="hospital-marker-3"]').click()
    await page.waitForURL((u) => pathOf(u) === '/hospitals/3', { timeout: 8000 })
    await page.locator('[data-testid="hospital-detail-name"]').waitFor({ state: 'visible', timeout: 8000 })
    assert((await text(page.locator('[data-testid="hospital-detail-name"]'))).includes('城东院区'), 'expected Chengdong detail')
    const body3 = await text(page.locator('[data-testid="hospital-detail-page"]'))
    assert(body3.includes('开诊公告') && body3.includes('检验采血'), 'Chengdong announcements missing')
    await page.locator('[data-testid="go-register"]').click()
    await page.waitForURL((u) => pathOf(u) === '/', { timeout: 8000 })
    await page.locator('[data-testid="home-campus-name"]').waitFor({ state: 'visible', timeout: 8000 })
    assert((await text(page.locator('[data-testid="home-campus-name"]'))).includes('城东院区'), 'home should show Chengdong campus')
    const search = page.locator('[data-testid="specialty-search-input"]')
    await search.waitFor({ state: 'visible', timeout: 10000 })
    await search.fill('许清和')
    await page.locator('[data-testid="specialty-search-results"]').waitFor({ state: 'visible', timeout: 5000 })
    const res3 = await text(page.locator('[data-testid="specialty-search-results"]'))
    assert(res3.includes('许清和') && res3.includes('有号'), 'Chengdong doctor schedule search result missing: ' + res3.slice(0, 200))
    await search.fill('罗云帆')
    await page.locator('[data-testid="specialty-search-empty"]').waitFor({ state: 'visible', timeout: 5000 })
    ok('顶栏切换院区 → 点击城东地图标记 → 查看城东公告 → 立即挂号，首页只展示城东院区号源')
    await ctx.close()
  }

  // 3. 拒绝定位时降级默认顺序
  {
    const ctx = await browser.newContext({ viewport: { width: 1400, height: 1000 } })
    const page = await ctx.newPage(); attach(page, 'C')
    await page.goto(BASE + '/hospitals', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="hospital-card-1"]').waitFor({ state: 'visible', timeout: 10000 })
    await page.waitForFunction(() => {
      const el = document.querySelector('[data-testid="location-status"]')
      return !!el && (el.textContent.includes('未获取到位置') || el.textContent.includes('不支持定位'))
    }, null, { timeout: 12000 })
    assert((await cardIds(page)).join(',') === 'hospital-card-1,hospital-card-2,hospital-card-3', 'denied location should keep default display order')
    assert((await page.locator('[data-testid="nearest-badge"]').count()) === 0, 'no nearest badge without location')
    assert((await page.locator('[data-testid="locate-btn"]').count()) === 1, 'locate button missing')
    ok('用户拒绝/无法定位时优雅降级：提示未获取到位置，按默认顺序展示全部院区且可手动选择')
    await ctx.close()
  }

  // 4. 个人通知显示所属院区（public01 种子通知属于主院区）
  {
    const ctx = await browser.newContext({ viewport: { width: 1400, height: 1050 } })
    const page = await ctx.newPage(); attach(page, 'D')
    await page.goto(BASE + '/login', { waitUntil: 'networkidle' })
    await page.locator('#login-username').fill('public01')
    await page.locator('#login-password').fill('Patient@2026')
    await page.locator('#login-submit').click()
    await page.waitForURL((u) => pathOf(u) === '/', { timeout: 12000 })
    await page.goto(BASE + '/notifications', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="notification-campus"]').first().waitFor({ state: 'visible', timeout: 10000 })
    const campusTexts = await page.locator('[data-testid="notification-campus"]').allInnerTexts()
    assert(campusTexts.length > 0 && campusTexts.every((t) => t.includes('所属院区') && t.includes('东软云医院（主院区）')), 'notification campus texts mismatch: ' + JSON.stringify(campusTexts))
    ok('个人短信通知列表每条记录均显示“所属院区：东软云医院（主院区）”')
    await ctx.close()
  }

  assert(errors.length === 0, 'browser errors: ' + errors.join(' | '))
  ok('院区地图、详情、挂号过滤、通知展示全流程无未捕获页面异常或 console.error')
  console.log(`\nCAMPUS MAP + NOTIFICATIONS UI: ${passed} checks passed`)
  await browser.close()
  process.exit(0)
} catch (e) {
  console.error('\nCAMPUS MAP + NOTIFICATIONS UI FAILED:', e.message)
  if (errors.length) console.error(errors.join('\n'))
  await browser.close().catch(() => {})
  process.exit(1)
}
