// 龙泉驿区真实医院参考（二乙及以上）+ 附近医院首页（地图标出我的位置）+ 基于真实医院科室的教学模拟预约挂号 E2E
// 前置：种子数据库已应用 006_longquanyi_hospitals_booking ~ 010_hospital_floor_locations，后端 18080 与前端 5173 已启动。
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
const nearbyCardIds = async (page) => page.locator('[data-testid^="nearby-hospital-card-"]').evaluateAll((els) => els.map((el) => el.getAttribute('data-testid')))
const visibleDialog = (page) => page.locator('.el-dialog:visible').first()
async function closeVisibleDialog(page) {
  const dlg = visibleDialog(page)
  await dlg.locator('.el-dialog__headerbtn').first().click()
  await dlg.waitFor({ state: 'hidden', timeout: 5000 })
}
async function waitNearbyReady(page) {
  await page.locator('[data-testid="nearby-hospitals-page"]').waitFor({ state: 'visible', timeout: 12000 })
  await page.locator('[data-testid^="nearby-hospital-card-"]').first().waitFor({ state: 'visible', timeout: 12000 })
}

const browser = await chromium.launch({ executablePath: CHROME, headless: true })
try {
  // 1. 真实医院列表 / 定位 / 等级筛选 / 6 家龙泉驿区二乙及以上医院
  {
    const ctx = await browser.newContext({
      viewport: { width: 1500, height: 1150 },
      geolocation: { latitude: 30.6530, longitude: 104.1882 },
      permissions: ['geolocation']
    })
    const page = await ctx.newPage(); attach(page, 'A')
    await page.goto(BASE + '/real-hospitals', { waitUntil: 'domcontentloaded' })
    await page.locator('[data-testid="real-distance-text"]').first().waitFor({ state: 'visible', timeout: 12000 })
    assert((await cardIds(page)).length === 6, 'expected 6 real hospital cards, got ' + (await cardIds(page)))
    const titles = (await page.locator('[data-testid^="real-hospital-card-"] .card-title strong').allInnerTexts()).map((s) => s.trim()).sort()
    const expectedTitles = ['成都市龙泉驿区第一人民医院', '成都市龙泉驿区中医医院', '成都市龙泉驿区妇幼保健院', '四川省第三人民医院（四川护理职业学院附属医院）', '四川省人民医院东院（龙泉院区）', '成都长江医院'].sort()
    assert(JSON.stringify(titles) === JSON.stringify(expectedTitles), 'card titles should be exactly the 6 Longquanyi hospitals: ' + titles)
    assert(!titles.includes('四川大学华西医院') && !titles.includes('成都市第三人民医院') && !titles.includes('四川省第五人民医院'), 'old Chengdu-wide pilot hospitals must be removed')
    const countText = async (id) => text(page.locator(`[data-testid="real-hospital-card-${id}"]`))
    assert((await countText(1)).includes('38 个官方公开科室'), 'LQ1 dept count missing')
    assert((await countText(2)).includes('35 个官方公开科室'), 'LQ2 dept count missing')
    assert((await countText(3)).includes('26 个官方公开科室'), 'LQ3 dept count missing')
    assert((await countText(4)).includes('31 个官方公开科室') && (await countText(4)).includes('三级乙等'), 'LQ4 dept count/grade missing')
    assert((await countText(5)).includes('54 个官方公开科室'), 'LQ5 dept count missing')
    assert((await countText(6)).includes('38 个官方公开科室') && (await countText(6)).includes('三级综合医院'), 'LQ6 dept count/grade missing')
    assert((await text(page.locator('[data-testid="real-hospitals-disclaimer"]'))).includes('不代表医院官方挂号信息'), 'disclaimer missing')
    assert((await cardIds(page))[0] === 'real-hospital-card-6', 'nearest card for 长江医院 geolocation should be LQ6 first')
    assert((await page.locator('[data-testid="real-hospital-card-6"] [data-testid="real-nearest-badge"]').count()) === 1, 'LQ6 should be marked nearest')
    ok('真实医院列表仅保留龙泉驿区 6 家（4 三甲 + 1 三乙 + 1 三级综合）：科室数/等级/免责声明正确；定位长江医院附近时长江医院排第一')

    await page.locator('[data-testid="real-grade-TERTIARY_A"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 4)
    await page.locator('[data-testid="real-grade-TERTIARY_B"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 1)
    assert((await cardIds(page)).join(',') === 'real-hospital-card-4', 'TERTIARY_B filter should show only 四川省第三人民医院')
    await page.locator('[data-testid="real-grade-TERTIARY"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 1)
    assert((await cardIds(page)).join(',') === 'real-hospital-card-6', 'TERTIARY filter should show only 成都长江医院')
    assert((await page.locator('[data-testid="real-grade-SECONDARY_A"]').count()) === 0 && (await page.locator('[data-testid="real-grade-SECONDARY_B"]').count()) === 0, 'no secondary hospitals currently in scope; empty grade chips should not render')
    await page.locator('[data-testid="real-grade-ALL"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 6)
    ok('等级筛选：三级甲等 4 家、三级乙等 1 家（四川省第三人民医院）、三级综合 1 家（成都长江医院）、全部 6 家')

    // 2. 长江医院详情：官方楼层位置 + 教学模拟预约入口 + 未公开位置不编造
    await page.locator('[data-testid="real-hospital-card-6"]').click()
    await page.waitForURL((u) => pathOf(u) === '/real-hospitals/6', { timeout: 8000 })
    await page.locator('[data-testid="real-hospital-detail-name"]').waitFor({ state: 'visible', timeout: 8000 })
    assert((await text(page.locator('[data-testid="real-hospital-detail-name"]'))).includes('成都长江医院'), 'LQ6 detail mismatch')
    assert((await page.locator('[data-testid="real-departments-section"] .dept-card').count()) === 38, 'LQ6 should list 38 departments')
    assert((await page.locator('[data-testid="real-departments-section"] .book-tag').count()) === 24, 'LQ6 should mark 24 departments as simulated-bookable')
    assert((await text(page.locator('[data-testid="real-detail-disclaimer"]'))).includes('教学模拟号源'), 'detail should explain simulated booking')
    assert((await page.locator('[data-testid="real-book-hospital"]').count()) === 1, 'hospital-level simulated booking button missing')
    const srcHref = await page.locator('[data-testid="real-source-link"]').getAttribute('href')
    assert(srcHref.includes('cdcj120.com'), 'LQ6 source link should point to official site: ' + srcHref)
    const search = page.locator('input[data-testid="real-dept-search"], [data-testid="real-dept-search"] input').first()
    await search.fill('呼吸内科')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 1)
    const respCard = page.locator('[data-testid="real-departments-section"] .dept-card').first()
    assert((await text(respCard)).includes('住院部大楼 · 8F · 内一科（呼吸内科）'), 'LQ6 呼吸内科 official location missing: ' + (await text(respCard)))
    assert((await respCard.locator('[data-testid^="dept-book-"]').count()) === 1, '呼吸内科 should have simulated booking button')
    await respCard.locator('[data-testid^="dept-guide-"]').click()
    let guide = page.locator('[data-testid="real-guide-dialog"]')
    await guide.waitFor({ state: 'visible', timeout: 5000 })
    assert((await text(guide.locator('[data-testid="guide-building"]'))).includes('住院部大楼'), 'guide building should be 住院部大楼')
    assert((await text(guide.locator('[data-testid="guide-floor"]'))).includes('8F'), 'guide floor should be 8F')
    assert((await text(guide.locator('[data-testid="guide-area"]'))).includes('内一科（呼吸内科）'), 'guide area mismatch')
    assert((await guide.locator('[data-testid="guide-steps"] li').count()) === 3, 'published location should have 3 steps')
    assert((await text(guide)).includes('采集日期') && (await text(guide)).includes('不代表医院官方挂号信息'), 'guide source/disclaimer missing')
    await closeVisibleDialog(page)
    ok('长江医院详情：38 个官方科室（24 个标注教学模拟可预约）、官网来源链接；呼吸内科位置指引展示 住院部大楼/8F/内一科（呼吸内科）、3 步路线与来源免责声明')

    await search.fill('神经内科')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 1)
    const neuroCard = page.locator('[data-testid="real-departments-section"] .dept-card').first()
    assert((await text(neuroCard)).includes('官网未公开固定楼层/诊室'), '神经内科 should show unpublished short text')
    await neuroCard.locator('[data-testid^="dept-guide-"]').click()
    guide = page.locator('[data-testid="real-guide-dialog"]')
    await guide.waitFor({ state: 'visible', timeout: 5000 })
    assert((await text(guide.locator('[data-testid="guide-building"]'))).includes('官网未公开'), 'unpublished building should show 官网未公开')
    assert((await text(guide.locator('[data-testid="guide-floor"]'))).includes('官网未公开'), 'unpublished floor should show 官网未公开')
    assert((await text(guide.locator('[data-testid="guide-note"]'))).includes('未公开') && !/\d{2,4}诊室/.test(await text(guide.locator('[data-testid="guide-note"]'))), 'unpublished note must not invent room numbers')
    assert((await guide.locator('[data-testid="guide-steps"] li').count()) === 1, 'unpublished location should show fallback guidance only')
    assert((await text(guide.locator('[data-testid="guide-steps"]'))).includes('综合服务台'), 'fallback should direct to service desk')
    await closeVisibleDialog(page)
    ok('长江医院神经内科：官网未公开固定楼层/诊室时展示“官网未公开”，不编造房号，仅给综合服务台/分诊台现场指引')

    await search.fill('重症医学科')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 1)
    const icuCard = page.locator('[data-testid="real-departments-section"] .dept-card').first()
    assert((await text(icuCard)).includes('仅作就医参考') && (await icuCard.locator('[data-testid^="dept-book-"]').count()) === 0, 'non-bookable department should be reference only')
    await ctx.close()
  }

  // 3. 附近医院首页（地图标出我的位置）→ 点击医院进入预约挂号页
  {
    const ctx = await browser.newContext({
      viewport: { width: 1500, height: 1150 },
      geolocation: { latitude: 30.5786, longitude: 104.2660 },
      permissions: ['geolocation']
    })
    const page = await ctx.newPage(); attach(page, 'B')
    await page.goto(BASE + '/', { waitUntil: 'domcontentloaded' })
    await page.locator('[data-testid="nearest-hospital-banner"]').waitFor({ state: 'visible', timeout: 15000 })
    await waitNearbyReady(page)
    assert((await page.locator('.nearby-hero h1').innerText()).includes('离你最近的医院'), 'home h1 should be 离你最近的医院')
    assert((await text(page.locator('[data-testid="nearest-hospital-name"]'))).includes('成都市龙泉驿区第一人民医院'), 'nearest hospital for 区一医院 geolocation should be LQ1')
    assert((await nearbyCardIds(page)).length === 6 && (await nearbyCardIds(page))[0] === 'nearby-hospital-card-1', 'nearest page should list 6 hospitals with LQ1 first')
    assert((await page.locator('[data-testid="nearby-hospital-card-1"] [data-testid="nearby-nearest-badge"]').count()) === 1, 'LQ1 card should show 离你最近 badge')
    assert((await page.locator('[data-testid="nearby-distance-text"]').first().innerText()).includes('距您约'), 'distance text missing')
    // 地图上必须标出用户自己的位置（高德 Marker 或降级示意图）
    await page.locator('[data-testid="hospital-map"] [data-testid="map-user-marker"]').first().waitFor({ state: 'visible', timeout: 10000 })
    assert((await page.locator('[data-testid="hospital-map"] [data-testid="map-user-marker"]').count()) === 1, 'user location marker should be rendered on the map')
    assert((await text(page.locator('[data-testid="nearby-location-strip"]'))).includes('已获取您的位置'), 'location strip should confirm location')
    assert((await text(page.locator('[data-testid="nearby-disclaimer"]'))).includes('教学模拟'), 'nearby disclaimer should state simulated teaching data')
    ok('登录前/游客首页为“离你最近的医院”：定位区一医院附近时最近医院为区一医院、距离排序 6 家、地图上标出“我的位置”蓝点')

    // 点击医院卡片 → 进入该医院预约挂号页
    await page.locator('[data-testid="nearby-hospital-card-3"]').click()
    await page.waitForURL((u) => pathOf(u) === '/booking/3', { timeout: 8000 })
    await page.locator('[data-testid="booking-hospital-name"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await text(page.locator('[data-testid="booking-hospital-name"]'))).includes('成都市龙泉驿区妇幼保健院'), 'booking page hospital mismatch')
    assert((await text(page.locator('[data-testid="booking-simulation-notice"]'))).includes('教学模拟'), 'booking page simulation notice missing')
    await page.locator('[data-testid="explorer-dept-count"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await page.locator('[data-testid="registration-departments"] .department-card').count()) === 16, 'LQ3 booking page should show 16 departments')
    await page.locator('[data-testid="schedule-stage"] [data-testid="registration-date-strip"] .date-card').first().waitFor({ state: 'visible', timeout: 8000 })
    assert((await page.locator('[data-testid="registration-date-strip"] .date-card').count()) === 7, 'booking page should show 7-day schedule strip')
    const navActive = await text(page.locator('header .portal-nav .nav-link.active'))
    assert(navActive.includes('预约挂号'), 'nav 预约挂号 should stay active on booking page, got: ' + navActive)
    await page.locator('[data-testid="booking-back-home"]').click()
    await page.waitForURL((u) => pathOf(u) === '/', { timeout: 8000 })
    await waitNearbyReady(page)
    ok('点击妇幼保健院卡片进入 /booking/3：显示所选医院 16 个公开科室、教学模拟声明与 7 天号源；返回按钮回到附近医院首页')

    // 区一医院详情 → “预约该科室（模拟）” → /booking/1?realDepartment=1 并预选神经内科
    await page.goto(BASE + '/real-hospitals/1', { waitUntil: 'domcontentloaded' })
    await page.locator('[data-testid="real-hospital-detail-name"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await page.locator('[data-testid="real-departments-section"] .dept-card').count()) === 38, 'LQ1 should list 38 departments')
    assert((await page.locator('[data-testid="real-departments-section"] .book-tag').count()) === 25, 'LQ1 should mark 25 departments as simulated-bookable')
    assert((await text(page.locator('[data-testid="real-departments-section"] .dept-card').first())).includes('住院部 · 13F · 神经内科'), 'LQ1 神经内科 should show official floor-index location: ' + (await text(page.locator('[data-testid="real-departments-section"] .dept-card').first())))
    const lq1Search = page.locator('input[data-testid="real-dept-search"], [data-testid="real-dept-search"] input').first()
    await lq1Search.fill('感染性疾病科')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 1)
    assert((await text(page.locator('[data-testid="real-departments-section"] .dept-card').first())).includes('官网未公开固定位置'), 'LQ1 感染性疾病科 not listed in the official floor index and should remain unpublished')
    await lq1Search.fill('')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="real-departments-section"] .dept-card').length === 38)
    await page.locator('[data-testid="dept-book-1"]').click()
    await page.waitForURL((u) => pathOf(u) === '/booking/1' && u.search.includes('realDepartment=1'), { timeout: 8000 })
    const explorer = page.locator('[data-testid="registration-explorer"]')
    await explorer.waitFor({ state: 'visible', timeout: 10000 })
    await page.locator('[data-testid="explorer-dept-count"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await text(page.locator('[data-testid="explorer-hospital-name"]'))).includes('成都市龙泉驿区第一人民医院'), 'booking page should show selected LQ1 hospital')
    assert((await text(page.locator('[data-testid="explorer-dept-count"]'))).includes('25'), 'LQ1 should load 25 bookable departments')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 25)
    const activeCard = explorer.locator('[data-testid="registration-departments"] .department-card.active')
    assert((await text(activeCard)).includes('神经内科'), 'preferred department from detail link should be selected: ' + (await text(activeCard)))
    ok('从区一医院详情点击“预约该科室（模拟）”：神经内科展示官网《住院部电梯楼层索引》位置（住院部·13F），未列入索引的感染性疾病科仍为“官网未公开固定位置”；进入 /booking/1?realDepartment=1 自动预选神经内科')

    // 旧链接 /?hospital=… 兼容跳转 /booking/…；/hospitals 重定向 /real-hospitals
    await page.goto(BASE + '/?hospital=6', { waitUntil: 'domcontentloaded' })
    await page.waitForURL((u) => pathOf(u) === '/booking/6', { timeout: 8000 })
    await page.locator('[data-testid="booking-hospital-name"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await text(page.locator('[data-testid="booking-hospital-name"]'))).includes('成都长江医院'), 'legacy /?hospital=6 redirect failed')
    await page.goto(BASE + '/hospitals', { waitUntil: 'domcontentloaded' })
    await page.waitForURL((u) => pathOf(u) === '/real-hospitals', { timeout: 15000 })
    await page.locator('header .portal-nav .nav-link.active').waitFor({ state: 'visible', timeout: 8000 })
    assert((await text(page.locator('header .portal-nav .nav-link.active'))).includes('龙泉驿医院'), 'nav item should be active with new label')
    const apiHosp = await (await page.request.get(BASE + '/api/public/real-hospitals')).json()
    assert(apiHosp.list.length === 6, 'API should return 6 hospitals')
    const apiDept1 = await (await page.request.get(BASE + '/api/public/departments?realHospitalId=1')).json()
    assert(apiDept1.list.length === 25, 'API departments for hospital 1 should be 25')
    const apiSched6 = await (await page.request.get(BASE + '/api/public/schedules?realHospitalId=6')).json()
    assert(apiSched6.list.length === 24 * 14, 'API schedules for hospital 6 should be 336, got ' + apiSched6.list.length)
    assert(apiSched6.list.every((s) => s.realHospitalId === 6 && s.realHospitalNameZh === '成都长江医院'), 'schedules should carry hospital attribution')
    const apiDetail1 = await (await page.request.get(BASE + '/api/public/real-hospitals/1')).json()
    const lq1Depts = apiDetail1.list[0].departments
    assert(lq1Depts.length === 38 && lq1Depts.filter((d) => d.locationPublished).length === 31, 'LQ1 official floor index should publish 31 locations, got ' + lq1Depts.filter((d) => d.locationPublished).length)
    const lq1Neuro = lq1Depts.find((d) => d.id === 1)
    assert(lq1Neuro.locationPublished && lq1Neuro.buildingZh === '住院部' && lq1Neuro.floorZh === '13F' && lq1Neuro.areaZh === '神经内科' && lq1Neuro.sourceUrl.includes('cdlqyyy.cn/about.aspx?mid=399&sid=421'), 'LQ1 神经内科 floor-index location mismatch: ' + JSON.stringify(lq1Neuro))
    const apiDetail2 = await (await page.request.get(BASE + '/api/public/real-hospitals/2')).json()
    assert(apiDetail2.list[0].departments.filter((d) => d.locationPublished).length === 33, 'LQ2 official distribution indexes should publish 33 locations')
    const apiDetail2Rehab = apiDetail2.list[0].departments.find((d) => d.nameZh === '康复医学中心')
    assert(apiDetail2Rehab.buildingZh === '门急诊医技楼' && apiDetail2Rehab.floorZh === '4F' && apiDetail2Rehab.locationNoteZh.includes('住院楼 5F—7F'), 'LQ2 康复医学中心 should show outpatient building 4F and inpatient 5F-7F note: ' + JSON.stringify(apiDetail2Rehab))
    const apiDetail4 = await (await page.request.get(BASE + '/api/public/real-hospitals/4')).json()
    assert(apiDetail4.list[0].departments.filter((d) => d.locationPublished).length === 24, 'LQ4 outpatient floor index should publish 24 locations')
    ok('旧链接 /?hospital=6 自动进入 /booking/6；/hospitals 重定向到 /real-hospitals 且导航高亮“龙泉驿医院”；API 按医院过滤正确；官网楼层索引位置入库（区一 31 / 区中医 33 / 省三 24 个公开位置）')
    await ctx.close()
  }

  // 4. 登录公众账号：第一眼看到“离你最近的医院”（地图标出我的位置），点医院进入预约，完成预约→我的挂号→就医指引→退号→短信
  {
    const ctx = await browser.newContext({
      viewport: { width: 1500, height: 1150 },
      geolocation: { latitude: 30.6530, longitude: 104.1882 },
      permissions: ['geolocation']
    })
    const page = await ctx.newPage(); attach(page, 'C')
    await page.goto(BASE + '/login', { waitUntil: 'domcontentloaded' })
    await page.locator('#login-username').waitFor({ state: 'visible', timeout: 10000 })
    await page.locator('#login-username').fill('public01')
    await page.locator('#login-password').fill('Patient@2026')
    await page.locator('#login-submit').click()
    await page.waitForURL((u) => pathOf(u) === '/', { timeout: 12000 })
    // 登录后第一眼 = 离你最近的医院界面（不是科室/号源界面）
    await page.locator('[data-testid="nearest-hospital-banner"]').waitFor({ state: 'visible', timeout: 15000 })
    await waitNearbyReady(page)
    assert((await text(page.locator('[data-testid="nearest-hospital-name"]'))).includes('成都长江医院'), 'after login nearest hospital should be 成都长江医院 for this geolocation')
    assert((await page.locator('[data-testid="registration-explorer"]').count()) === 0, 'booking explorer must not be shown as the first screen after login')
    await page.locator('[data-testid="hospital-map"] [data-testid="map-user-marker"]').first().waitFor({ state: 'visible', timeout: 10000 })
    assert((await page.locator('[data-testid="hospital-map"] [data-testid="map-user-marker"]').count()) === 1, 'user marker missing on nearest map after login')
    assert((await nearbyCardIds(page))[0] === 'nearby-hospital-card-6', 'nearest hospital card should be LQ6 first')
    ok('登录公众账号后第一眼是“离你最近的医院”：最近为成都长江医院、6 家按距离排序，地图上标出“我的位置”，未直接展开号源列表')

    // 点击最近医院 → 进入 /booking/6
    await page.locator('[data-testid="nearest-book-btn"]').click()
    await page.waitForURL((u) => pathOf(u) === '/booking/6', { timeout: 8000 })
    const explorer = page.locator('[data-testid="registration-explorer"]')
    await explorer.waitFor({ state: 'visible', timeout: 12000 })
    await page.waitForFunction(() => (document.querySelector('[data-testid="explorer-dept-count"]')?.textContent || '').includes('24'))
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 24)
    assert((await text(page.locator('[data-testid="explorer-hospital-name"]'))).includes('成都长江医院'), 'hospital 6 not selected')
    assert((await page.locator('[data-testid="registration-departments"] .department-card.active').innerText()).includes('呼吸内科'), 'LQ6 default department should be 呼吸内科')
    ok('点击最近医院“进入预约挂号”后进入 /booking/6：只加载成都长江医院 24 个公开科室并默认选中呼吸内科')

    await page.locator('[data-testid="dept-category-内科"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 7)
    await page.locator('[data-testid="registration-departments"] .department-card', { hasText: '呼吸内科' }).click()
    await page.locator('[data-testid="schedule-stage"] [data-testid="registration-date-strip"] .date-card').first().waitFor({ state: 'visible', timeout: 8000 })
    const dateCards = page.locator('[data-testid="registration-date-strip"] .date-card')
    assert((await dateCards.count()) === 7, 'date strip should show 7 cards')
    // 选取一个未来日期（避免依赖今天是否有号）
    const futureCard = dateCards.nth(1)
    assert((await text(futureCard)).includes('有号'), 'tomorrow should have simulated slots: ' + (await text(futureCard)))
    await futureCard.click()
    await page.locator('[data-testid="registration-doctors"] .doctor-card-head').first().waitFor({ state: 'visible', timeout: 6000 })
    const doctorHead = page.locator('[data-testid="registration-doctors"] .doctor-card-head').first()
    assert((await text(doctorHead)).includes('教学医生'), 'doctor should be a teaching simulation doctor: ' + (await text(doctorHead)))
    await doctorHead.click()
    const slotDetails = page.locator('[data-testid="doctor-slot-details"]')
    await slotDetails.waitFor({ state: 'visible', timeout: 5000 })
    const bookBtn = slotDetails.locator('button[data-testid^="book-"]').first()
    await bookBtn.waitFor({ state: 'visible', timeout: 5000 })
    await bookBtn.click()
    const bookDialog = page.locator('.el-dialog').filter({ has: page.locator('.book-info, .success-box') }).first()
    await bookDialog.waitFor({ state: 'visible', timeout: 6000 })
    const dialogText = await text(bookDialog)
    assert(dialogText.includes('成都长江医院') && dialogText.includes('教学模拟'), 'booking dialog should show hospital + simulation tag: ' + dialogText.slice(0, 240))
    assert(dialogText.includes('呼吸内科') && dialogText.includes('教学医生'), 'booking dialog should show department and simulated doctor')
    // 选择就诊人：使用信誉正常（100 分）的就诊人王小雨，避免受本机历史数据中其他就诊人信誉限制影响
    const patientSelect = bookDialog.locator('.el-select').first()
    await patientSelect.waitFor({ state: 'visible', timeout: 8000 })
    await patientSelect.click()
    await page.locator('.el-select-dropdown__item:visible', { hasText: '王小雨' }).first().click()
    await bookDialog.locator('.el-dialog__footer button', { hasText: '确认预约' }).click()
    const successBox = bookDialog.locator('.success-box')
    const dupContinue = page.locator('[data-testid="duplicate-confirm-continue"]')
    await Promise.race([
      successBox.waitFor({ state: 'visible', timeout: 10000 }),
      dupContinue.waitFor({ state: 'visible', timeout: 10000 }),
    ])
    if (await dupContinue.isVisible().catch(() => false)) {
      await dupContinue.click()
    }
    await successBox.waitFor({ state: 'visible', timeout: 10000 })
    const successText = await text(successBox)
    assert(successText.includes('成都长江医院') && successText.includes('教学模拟号源'), 'success box should show hospital + simulation tag: ' + successText)
    const regMatch = successText.match(/[A-Z]{2,}[0-9A-Za-z-]{6,}/)
    assert(regMatch, 'registrationNo not found in success box: ' + successText)
    const registrationNo = regMatch[0]
    ok(`登录后在返回到达的 /booking/6 完成呼吸内科教学模拟预约（单号 ${registrationNo}），弹窗明确展示预约医院与“教学模拟号源”`)

    // 我的挂号：医院列 + 就医指引使用官网公开位置 + 退号
    await page.goto(BASE + '/my-registrations', { waitUntil: 'domcontentloaded' })
    await page.locator('.el-table__row').first().waitFor({ state: 'visible', timeout: 8000 })
    const row = page.locator('.el-table__row', { hasText: registrationNo }).first()
    await row.waitFor({ state: 'visible', timeout: 6000 })
    const rowText = await text(row)
    assert(rowText.includes('成都长江医院') && rowText.includes('教学模拟号源'), 'my registrations row should show hospital + simulation tag: ' + rowText.slice(0, 200))
    // 新增“就诊位置”列：直接显示已预约科室的官网公开位置，并可打开位置详情弹窗
    const locationCell = row.locator(`[data-testid="my-reg-location-${registrationNo}"]`)
    const locationCellText = await text(locationCell)
    assert(locationCellText.includes('住院部大楼') && locationCellText.includes('8F') && locationCellText.includes('内一科（呼吸内科）'), 'my registrations row should show booked department official location: ' + locationCellText)
    await row.locator(`[data-testid="my-reg-view-location-${registrationNo}"]`).click()
    const locDialog = page.locator('[data-testid="my-reg-location-dialog"]')
    await locDialog.waitFor({ state: 'visible', timeout: 6000 })
    assert((await text(locDialog.locator('[data-testid="location-summary"]'))).includes('住院部大楼 · 8F · 内一科（呼吸内科）'), 'location dialog summary mismatch: ' + (await text(locDialog.locator('[data-testid="location-summary"]'))))
    assert((await text(locDialog.locator('[data-testid="location-building"]'))).includes('住院部大楼'), 'location dialog building mismatch')
    assert((await text(locDialog.locator('[data-testid="location-floor"]'))).includes('8F'), 'location dialog floor mismatch')
    assert((await text(locDialog.locator('[data-testid="location-area"]'))).includes('内一科（呼吸内科）'), 'location dialog area mismatch')
    assert((await text(locDialog.locator('[data-testid="location-address"]'))).includes('灵龙东路99号'), 'location dialog should show official LQ6 address: ' + (await text(locDialog.locator('[data-testid="location-address"]'))))
    assert((await text(locDialog.locator('[data-testid="location-phone"]'))).includes('028-84615789'), 'location dialog should show official LQ6 phone')
    const locNoteText = await text(locDialog.locator('[data-testid="location-note"]'))
    assert(locNoteText.includes('住院部大楼') && locNoteText.includes('具体诊室以现场') && !/\d{2,3}诊室/.test(locNoteText), 'location dialog note should point to official floor index without inventing room numbers: ' + locNoteText.slice(0, 160))
    assert((await locDialog.locator('[data-testid="location-source-link"]').getAttribute('href')).includes('cdcj120.com/sys-nd/47.html'), 'location dialog official source link mismatch')
    assert((await locDialog.locator('[data-testid="location-verified-at"]').innerText()).includes('2026-12-29'), 'location dialog verified date mismatch')
    assert((await locDialog.locator('[data-testid="location-amap-link"]').getAttribute('href')).includes('uri.amap.com/marker?position=104.188196,30.653013'), 'location dialog AMap navigation link mismatch')
    assert((await locDialog.locator('[data-testid="location-hospital-link"]').getAttribute('href')).endsWith('/real-hospitals/6'), 'location dialog public hospital info link mismatch')
    assert((await text(locDialog)).includes('不代表医院官方挂号或真实出诊'), 'location dialog should keep teaching-simulation disclaimer')
    await page.keyboard.press('Escape')
    await locDialog.waitFor({ state: 'hidden', timeout: 5000 })
    ok('我的挂号新增“就诊位置”列：已预约的长江医院呼吸内科直接显示 住院部大楼 · 8F · 内一科（呼吸内科）；“查看位置”弹窗展示医院地址/电话/官网来源/采集日期/位置说明，并提供高德导航与医院公开信息链接')

    await row.locator('button', { hasText: '查看指引' }).click()
    const guideDialog = page.locator('[data-testid="visit-guide-dialog"]')
    await guideDialog.waitFor({ state: 'visible', timeout: 6000 })
    await page.waitForFunction(() => {
      const el = document.querySelector('[data-testid="visit-guide-dialog"]')
      return el && el.innerText.includes('住院部大楼')
    }, { timeout: 6000 })
    const guideText = await text(guideDialog)
    assert(guideText.includes('成都长江医院') && guideText.includes('住院部大楼') && guideText.includes('8F') && guideText.includes('内一科（呼吸内科）'), 'visit guide should use official published location: ' + guideText.slice(0, 320))
    assert(guideText.includes('教学模拟'), 'visit guide should mark teaching simulation')
    await page.keyboard.press('Escape')
    await guideDialog.waitFor({ state: 'hidden', timeout: 5000 })

    await row.locator('button', { hasText: '退号' }).click()
    const cancelDialog = visibleDialog(page)
    await cancelDialog.waitFor({ state: 'visible', timeout: 5000 })
    assert((await text(cancelDialog)).includes('成都长江医院'), 'cancel dialog should include hospital name')
    await cancelDialog.locator('.el-dialog__footer button', { hasText: '确认' }).click()
    await page.waitForFunction((no) => {
      const rows = [...document.querySelectorAll('.el-table__row')]
      const target = rows.find((el) => el.innerText.includes(no))
      return target && target.innerText.includes('已退号')
    }, registrationNo, { timeout: 10000 })
    ok('我的挂号“预约医院（教学模拟）”列与就医指引使用长江医院官网公开位置（住院部大楼/8F/内一科（呼吸内科））并标注教学模拟；退号后状态变为已退号')

    // 未公开位置：妇幼保健院（LQ3）全部科室官网未公开固定位置 → 我的挂号显示“官网未公开固定位置”，弹窗给医院地址/电话/导航但不编造楼层
    await page.goto(BASE + '/booking/3', { waitUntil: 'domcontentloaded' })
    await page.locator('[data-testid="registration-explorer"]').waitFor({ state: 'visible', timeout: 12000 })
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 16)
    await page.locator('[data-testid="schedule-stage"] [data-testid="registration-date-strip"] .date-card').nth(1).click()
    await page.locator('[data-testid="registration-doctors"] .doctor-card-head').first().waitFor({ state: 'visible', timeout: 8000 })
    await page.locator('[data-testid="registration-doctors"] .doctor-card-head').first().click()
    const slot3 = page.locator('[data-testid="doctor-slot-details"]')
    await slot3.waitFor({ state: 'visible', timeout: 6000 })
    await slot3.locator('button[data-testid^="book-"]').first().click()
    const dlg3 = page.locator('.el-dialog').filter({ has: page.locator('.book-info, .success-box') }).first()
    await dlg3.waitFor({ state: 'visible', timeout: 8000 })
    const psel3 = dlg3.locator('.el-select').first()
    await psel3.waitFor({ state: 'visible', timeout: 8000 })
    await psel3.click()
    await page.locator('.el-select-dropdown__item:visible', { hasText: '王小雨' }).first().click()
    await dlg3.locator('.el-dialog__footer button', { hasText: '确认预约' }).click()
    const dup3 = page.locator('[data-testid="duplicate-confirm-continue"]')
    await Promise.race([
      dlg3.locator('.success-box').waitFor({ state: 'visible', timeout: 10000 }),
      dup3.waitFor({ state: 'visible', timeout: 10000 }),
    ])
    if (await dup3.isVisible().catch(() => false)) await dup3.click()
    await dlg3.locator('.success-box').waitFor({ state: 'visible', timeout: 10000 })
    const success3 = await text(dlg3.locator('.success-box'))
    const reg3Match = success3.match(/[A-Z]{2,}[0-9A-Za-z-]{6,}/)
    assert(reg3Match, 'LQ3 registrationNo not found: ' + success3)
    const registrationNo3 = reg3Match[0]
    await page.goto(BASE + '/my-registrations', { waitUntil: 'domcontentloaded' })
    await page.locator('.el-table__row').first().waitFor({ state: 'visible', timeout: 8000 })
    const row3 = page.locator('.el-table__row', { hasText: registrationNo3 }).first()
    await row3.waitFor({ state: 'visible', timeout: 6000 })
    const cell3 = row3.locator(`[data-testid="my-reg-location-${registrationNo3}"]`)
    const cell3Text = await text(cell3)
    assert(cell3Text.includes('官网未公开固定位置'), 'unpublished dept row should show 官网未公开固定位置: ' + cell3Text)
    assert(!/\d+\s*F|住院部|门诊楼|门急诊医技楼/.test(cell3Text), 'unpublished row must not fabricate a building/floor: ' + cell3Text)
    await row3.locator(`[data-testid="my-reg-view-location-${registrationNo3}"]`).click()
    const locDlg3 = page.locator('[data-testid="my-reg-location-dialog"]')
    await locDlg3.waitFor({ state: 'visible', timeout: 6000 })
    assert((await locDlg3.locator('[data-testid="location-unpublished-alert"]').count()) === 1, 'unpublished location dialog should show an explicit notice')
    assert((await locDlg3.locator('[data-testid="location-published-box"]').count()) === 0, 'unpublished location dialog must not show a published location box')
    assert((await locDlg3.locator('[data-testid="location-building"]').count()) === 0, 'unpublished location dialog must not render building/floor fields')
    assert((await text(locDlg3.locator('[data-testid="location-address"]'))).includes('玉扬路383号'), 'unpublished dialog should still show official hospital address')
    assert((await text(locDlg3.locator('[data-testid="location-phone"]'))).includes('028-69330780'), 'unpublished dialog should show hospital phone')
    const note3 = await text(locDlg3.locator('[data-testid="location-note"]'))
    assert(note3.includes('未公开') && !/\d{2,3}诊室/.test(note3), 'unpublished note must say 官网未公开 and not invent a room: ' + note3.slice(0, 160))
    assert((await locDlg3.locator('[data-testid="location-source-link"]').getAttribute('href')).includes('lqyqfybjy.com'), 'unpublished dialog should link the official department directory')
    assert((await locDlg3.locator('[data-testid="location-amap-link"]').getAttribute('href')).includes('uri.amap.com/marker?position=104.271478,30.58013'), 'unpublished dialog should still offer AMap navigation')
    assert((await locDlg3.locator('[data-testid="location-hospital-link"]').getAttribute('href')).endsWith('/real-hospitals/3'), 'unpublished dialog hospital info link mismatch')
    await page.keyboard.press('Escape')
    await locDlg3.waitFor({ state: 'hidden', timeout: 5000 })
    // 退掉本次妇幼保健院测试预约，释放号源
    await row3.locator('button', { hasText: '退号' }).click()
    const cancel3 = visibleDialog(page)
    await cancel3.waitFor({ state: 'visible', timeout: 5000 })
    await cancel3.locator('.el-dialog__footer button', { hasText: '确认' }).click()
    await page.waitForFunction((no) => {
      const rows = [...document.querySelectorAll('.el-table__row')]
      const target = rows.find((el) => el.innerText.includes(no))
      return target && target.innerText.includes('已退号')
    }, registrationNo3, { timeout: 10000 })
    ok('未公开位置：妇幼保健院预约在“我的挂号”显示“官网未公开固定位置”，位置弹窗给出医院地址/电话/官方来源/导航，不编造楼层或诊室；测试预约已退号释放号源')

    // 短信通知包含医院归属
    await page.goto(BASE + '/notifications', { waitUntil: 'domcontentloaded' })
    await page.locator('[data-testid="sms-notification-list"]').waitFor({ state: 'visible', timeout: 8000 })
    const notifyText = await text(page.locator('[data-testid="sms-notification-list"]'))
    assert(notifyText.includes('成都长江医院') && notifyText.includes('教学模拟'), 'SMS notification should include hospital name and simulation wording')
    assert(notifyText.includes(registrationNo), 'SMS notification should reference the registration')
    ok('模拟短信通知包含“成都长江医院·教学模拟号源”与挂号单号，不冒充医院真实短信')
    await ctx.close()
  }

  assert(errors.length === 0, 'browser errors: ' + errors.join(' | '))
  ok('全流程无未捕获页面异常或 console.error')
  console.log(`\nLONGQUANYI NEAREST-HOSPITAL + BOOKING UI: ${passed} checks passed`)
  await browser.close()
  process.exit(0)
} catch (e) {
  console.error('\nLONGQUANYI NEAREST-HOSPITAL + BOOKING UI FAILED:', e.message)
  if (errors.length) console.error(errors.join('\n'))
  await browser.close().catch(() => {})
  process.exit(1)
}
