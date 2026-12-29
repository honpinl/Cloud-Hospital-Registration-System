// 龙泉驿区真实医院参考（二乙及以上）+ 基于真实医院科室的教学模拟预约挂号 E2E
// 前置：种子数据库已应用 006_longquanyi_hospitals_booking，后端 18080 与前端 5173 已启动。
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
const visibleDialog = (page) => page.locator('.el-dialog:visible').first()
async function closeVisibleDialog(page) {
  const dlg = visibleDialog(page)
  await dlg.locator('.el-dialog__headerbtn').first().click()
  await dlg.waitFor({ state: 'hidden', timeout: 5000 })
}

const browser = await chromium.launch({ executablePath: CHROME, headless: true })
try {
  // 1. 列表 / 定位 / 等级筛选 / 6 家龙泉驿区二乙及以上医院
  {
    const ctx = await browser.newContext({
      viewport: { width: 1500, height: 1150 },
      geolocation: { latitude: 30.6530, longitude: 104.1882 },
      permissions: ['geolocation']
    })
    const page = await ctx.newPage(); attach(page, 'A')
    await page.goto(BASE + '/real-hospitals', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="real-distance-text"]').first().waitFor({ state: 'visible', timeout: 12000 })
    assert((await cardIds(page)).length === 6, 'expected 6 real hospital cards, got ' + (await cardIds(page)))
    const allText = await text(page.locator('[data-testid="real-hospital-list"]'))
    for (const expect of ['成都市龙泉驿区第一人民医院', '成都市龙泉驿区中医医院', '成都市龙泉驿区妇幼保健院', '四川省第三人民医院（四川护理职业学院附属医院）', '四川省人民医院东院（龙泉院区）', '成都长江医院']) {
      assert(allText.includes(expect), 'hospital missing: ' + expect)
    }
    const countText = async (id) => text(page.locator(`[data-testid="real-hospital-card-${id}"]`))
    assert((await countText(1)).includes('38 个官方公开科室'), 'LQ1 dept count missing')
    assert((await countText(2)).includes('35 个官方公开科室'), 'LQ2 dept count missing')
    assert((await countText(3)).includes('26 个官方公开科室'), 'LQ3 dept count missing')
    assert((await countText(4)).includes('31 个官方公开科室') && (await countText(4)).includes('三级乙等'), 'LQ4 dept count/grade missing')
    assert((await countText(5)).includes('54 个官方公开科室'), 'LQ5 dept count missing')
    assert((await countText(6)).includes('38 个官方公开科室') && (await countText(6)).includes('三级综合医院'), 'LQ6 dept count/grade missing')
    const titles = (await page.locator('[data-testid^="real-hospital-card-"] .card-title strong').allInnerTexts()).map((s) => s.trim()).sort()
    const expectedTitles = ['成都市龙泉驿区第一人民医院', '成都市龙泉驿区中医医院', '成都市龙泉驿区妇幼保健院', '四川省第三人民医院（四川护理职业学院附属医院）', '四川省人民医院东院（龙泉院区）', '成都长江医院'].sort()
    assert(JSON.stringify(titles) === JSON.stringify(expectedTitles), 'card titles should be exactly the 6 Longquanyi hospitals: ' + titles)
    assert(!titles.includes('四川大学华西医院') && !titles.includes('成都市第三人民医院') && !titles.includes('四川省第五人民医院'), 'old Chengdu-wide pilot hospitals must be removed')
    assert((await text(page.locator('[data-testid="real-hospitals-disclaimer"]'))).includes('不代表医院官方挂号信息'), 'disclaimer missing')
    assert((await cardIds(page))[0] === 'real-hospital-card-6', 'nearest card for 长江医院 geolocation should be LQ6 first')
    assert((await page.locator('[data-testid="real-hospital-card-6"] [data-testid="real-nearest-badge"]').count()) === 1, 'LQ6 should be marked nearest')
    ok('真实医院列表仅保留龙泉驿区 6 家（4 三甲 + 1 三乙 + 1 三级综合）：科室数/等级/免责声明正确；定位长江医院附近时长江医院排第一')

    await page.locator('[data-testid="real-grade-TERTIARY_A"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid^="real-hospital-card-"]').length === 4)
    assert((await cardIds(page)).sort().join(',') === ['real-hospital-card-1', 'real-hospital-card-2', 'real-hospital-card-3', 'real-hospital-card-5'].sort().join(','), 'TERTIARY_A filter mismatch')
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
    assert((await text(guide.locator('[data-testid="guide-note"]'))).includes('住院部大楼') && (await text(guide.locator('[data-testid="guide-note"]'))).includes('住院部大楼'), 'guide note should cite official floor index')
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

  // 3. 龙泉驿区第一人民医院详情 → “预约该科室（模拟）”跳到首页并预选科室
  {
    const ctx = await browser.newContext({ viewport: { width: 1500, height: 1150 } })
    const page = await ctx.newPage(); attach(page, 'B')
    await page.goto(BASE + '/real-hospitals/1', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="real-hospital-detail-name"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await page.locator('[data-testid="real-departments-section"] .dept-card').count()) === 38, 'LQ1 should list 38 departments')
    assert((await page.locator('[data-testid="real-departments-section"] .book-tag').count()) === 25, 'LQ1 should mark 25 departments as simulated-bookable')
    assert((await text(page.locator('[data-testid="real-departments-section"] .dept-card').first())).includes('官网未公开固定位置'), 'LQ1 department should mark location unpublished')
    await page.locator('[data-testid="dept-book-1"]').click()
    await page.waitForURL((u) => pathOf(u) === '/' && u.search.includes('hospital=1') && u.search.includes('realDepartment=1'), { timeout: 8000 })
    const explorer = page.locator('[data-testid="registration-explorer"]')
    await explorer.waitFor({ state: 'visible', timeout: 10000 })
    await page.locator('[data-testid="explorer-dept-count"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await text(page.locator('[data-testid="explorer-hospital-name"]'))).includes('成都市龙泉驿区第一人民医院'), 'home should show selected LQ1 hospital')
    assert((await text(page.locator('[data-testid="explorer-dept-count"]'))).includes('25'), 'LQ1 should load 25 bookable departments')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 25)
    const activeCard = explorer.locator('[data-testid="registration-departments"] .department-card.active')
    assert((await text(activeCard)).includes('神经内科'), 'preferred department from detail link should be selected: ' + (await text(activeCard)))
    assert((await page.locator('[data-testid="schedule-stage"] [data-testid="registration-date-strip"] .date-card').count()) === 7, 'date strip should show 7 days')
    ok('从区一医院详情点击“预约该科室（模拟）”：首页记忆所选医院并只加载该院 25 个科室，自动预选神经内科并显示近 7 天教学模拟号源')

    // 4. 首页医院切换 + 文案 / 路由 / 分类数量
    await page.goto(BASE + '/', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="booking-hospital-selector"]').waitFor({ state: 'visible', timeout: 10000 })
    assert((await page.locator('button[data-testid^="booking-hospital-"]').count()) === 6, 'home should list 6 bookable hospitals')
    assert((await text(page.locator('[data-testid="home-simulation-notice"]'))).includes('教学模拟') && (await text(page.locator('[data-testid="home-simulation-notice"]'))).includes('不代表医院真实出诊信息'), 'home simulation notice mismatch')
    await page.locator('[data-testid="booking-hospital-3"]').click()
    await page.waitForFunction(() => (document.querySelector('[data-testid="explorer-dept-count"]')?.textContent || '').includes('16'))
    assert((await text(page.locator('[data-testid="explorer-hospital-name"]'))).includes('成都市龙泉驿区妇幼保健院'), 'switch to LQ3 failed')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 16)
    assert((await page.locator('[data-testid="department-category-chips"] .category-chip').count()) === 7, 'LQ3 should show ALL + 6 categories')
    await page.locator('[data-testid="booking-hospital-5"]').click()
    await page.waitForFunction(() => (document.querySelector('[data-testid="explorer-dept-count"]')?.textContent || '').includes('35'))
    assert((await text(page.locator('[data-testid="explorer-hospital-name"]'))).includes('四川省人民医院东院（龙泉院区）'), 'switch to LQ5 failed')
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 35)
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
    ok('首页医院切换仅显示所选医院（妇幼 16 科 / 省医东院 35 科）；simulation notice 明确教学模拟；/hospitals 重定向到 /real-hospitals 且导航高亮“龙泉驿医院”；API 按医院过滤正确')
    await ctx.close()
  }

  // 5. 登录公众账号，在成都长江医院完成一次教学模拟预约 → 我的挂号/就医指引/短信 → 退号
  {
    const ctx = await browser.newContext({ viewport: { width: 1500, height: 1150 } })
    const page = await ctx.newPage(); attach(page, 'C')
    await page.goto(BASE + '/login', { waitUntil: 'networkidle' })
    await page.locator('#login-username').fill('public01')
    await page.locator('#login-password').fill('Patient@2026')
    await page.locator('#login-submit').click()
    await page.waitForURL((u) => pathOf(u) === '/', { timeout: 12000 })
    const explorer = page.locator('[data-testid="registration-explorer"]')
    await explorer.waitFor({ state: 'visible', timeout: 12000 })
    await page.locator('[data-testid="booking-hospital-6"]').click()
    await page.waitForFunction(() => (document.querySelector('[data-testid="explorer-dept-count"]')?.textContent || '').includes('24'))
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 24)
    assert((await text(page.locator('[data-testid="explorer-hospital-name"]'))).includes('成都长江医院'), 'hospital 6 not selected')
    await page.locator('[data-testid="dept-category-内科"]').click()
    await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 7)
    await page.locator('[data-testid="registration-departments"] .department-card', { hasText: '呼吸内科' }).click()
    await page.locator('[data-testid="schedule-stage"] [data-testid="registration-date-strip"] .date-card').first().waitFor({ state: 'visible', timeout: 8000 })
    const dateCards = page.locator('[data-testid="registration-date-strip"] .date-card')
    assert((await dateCards.count()) === 7, 'date strip should show 7 cards')
    const secondDate = dateCards.nth(1)
    assert((await text(secondDate)).includes('有号'), 'tomorrow should have simulated slots: ' + (await text(secondDate)))
    await secondDate.click()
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
    // 选择就诊人（public01 名下有多位就诊人时）
    const patientSelect = bookDialog.locator('.el-select').first()
    await patientSelect.waitFor({ state: 'visible', timeout: 8000 })
    if (!(await text(patientSelect)).match(/王建国|王小雨/)) {
      await patientSelect.click()
      await page.locator('.el-select-dropdown__item:visible').first().click()
    }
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
    ok(`登录公众账号后在成都长江医院呼吸内科完成教学模拟预约（单号 ${registrationNo}），弹窗明确展示预约医院与“教学模拟号源”`)

    // 我的挂号：医院列 + 就医指引使用官网公开位置 + 退号
    await page.goto(BASE + '/my-registrations', { waitUntil: 'networkidle' })
    await page.locator('.el-table__row').first().waitFor({ state: 'visible', timeout: 8000 })
    const row = page.locator('.el-table__row', { hasText: registrationNo }).first()
    await row.waitFor({ state: 'visible', timeout: 6000 })
    const rowText = await text(row)
    assert(rowText.includes('成都长江医院') && rowText.includes('教学模拟号源'), 'my registrations row should show hospital + simulation tag: ' + rowText.slice(0, 200))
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
    ok('我的挂号新增“预约医院（教学模拟）”列；就医指引使用长江医院官网公开位置（住院部大楼/8F/内一科（呼吸内科））并标注教学模拟；退号后状态变为已退号')

    // 短信通知包含医院归属
    await page.goto(BASE + '/notifications', { waitUntil: 'networkidle' })
    await page.locator('[data-testid="sms-notification-list"]').waitFor({ state: 'visible', timeout: 8000 })
    const notifyText = await text(page.locator('[data-testid="sms-notification-list"]'))
    assert(notifyText.includes('成都长江医院') && notifyText.includes('教学模拟'), 'SMS notification should include hospital name and simulation wording')
    assert(notifyText.includes(registrationNo), 'SMS notification should reference the registration')
    ok('模拟短信通知包含“成都长江医院·教学模拟号源”与挂号单号，不冒充医院真实短信')
    await ctx.close()
  }

  assert(errors.length === 0, 'browser errors: ' + errors.join(' | '))
  ok('全流程无未捕获页面异常或 console.error')
  console.log(`\nLONGQUANYI REAL HOSPITAL + SIMULATED BOOKING UI: ${passed} checks passed`)
  await browser.close()
  process.exit(0)
} catch (e) {
  console.error('\nLONGQUANYI REAL HOSPITAL + SIMULATED BOOKING UI FAILED:', e.message)
  if (errors.length) console.error(errors.join('\n'))
  await browser.close().catch(() => {})
  process.exit(1)
}
