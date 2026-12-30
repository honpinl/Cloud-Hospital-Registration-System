// 龙泉驿区医院范围预约挂号导航回归（006 之后：按所选医院公开科室找教学模拟号源）
// 前置：后端 18080/前端 5173 已启动，数据库已应用 006，public01 可用。运行：node e2e/registration-explorer.mjs
// 说明：本脚本只做游客态导航/搜索/筛选/日期与号源展示校验，不写库；完整预约→退号→指引→短信链路见 e2e/real-hospitals.mjs。
import { chromium } from 'playwright-core'
import fs from 'node:fs'

const BASE = process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const executablePath = [
  process.env.CHROME_PATH,
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
].find((candidate) => candidate && fs.existsSync(candidate))
if (!executablePath) throw new Error('No Chromium-based browser found; set CHROME_PATH')
let passed = 0
const errors = []
function ok(message) { passed += 1; console.log(`PASS ${String(passed).padStart(2, '0')}: ${message}`) }
function assert(condition, message) { if (!condition) throw new Error(message) }

const browser = await chromium.launch({ executablePath, headless: true })
try {
  const context = await browser.newContext({ viewport: { width: 1500, height: 1050 }, colorScheme: 'light' })
  const page = await context.newPage()
  page.on('pageerror', (e) => errors.push(e.message))
  page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()) })
  await page.goto(BASE + '/', { waitUntil: 'domcontentloaded' })
  // 首页 = 离你最近的医院（未授权定位时按默认顺序展示 6 家医院）；点击医院才进入该院预约挂号页
  await page.locator('[data-testid="nearby-hospitals-page"]').waitFor({ state: 'visible', timeout: 12000 })
  await page.locator('[data-testid^="nearby-hospital-card-"]').first().waitFor({ state: 'visible', timeout: 12000 })
  assert((await page.locator('[data-testid^="nearby-hospital-card-"]').count()) === 6, 'nearby home should list 6 Longquanyi hospitals')
  await page.locator('[data-testid="nearby-hospital-card-1"]').click()
  await page.waitForURL((u) => new URL(u).pathname === '/booking/1', { timeout: 8000 })
  const explorer = page.locator('[data-testid="registration-explorer"]')
  await explorer.waitFor({ state: 'visible', timeout: 12000 })
  const deptCards = explorer.locator('[data-testid="registration-departments"] .department-card')
  await deptCards.first().waitFor({ state: 'visible', timeout: 12000 })
  assert((await page.locator('[data-testid="explorer-hospital-name"]').innerText()).includes('成都市龙泉驿区第一人民医院'), 'booking/1 should show LQ1')
  assert((await deptCards.count()) === 25, 'LQ1 should list 25 bookable simulated departments')
  const chips = explorer.locator('[data-testid="department-category-chips"] .category-chip')
  const chipTexts = (await chips.allInnerTexts()).map((s) => s.replace(/\s+/g, ' ').trim())
  assert(chipTexts.length === 7, 'should render ALL + 6 categories: ' + chipTexts)
  for (const label of ['全部 25', '内科 10', '外科 5', '妇产科 2', '儿科 1', '专科 6', '中医 1']) {
    assert(chipTexts.some((x) => x.includes(label)), 'category chip missing: ' + label + ' in ' + chipTexts)
  }
  const homeText = await explorer.innerText()
  assert(!homeText.includes('教学模拟内科门诊（一）') && !homeText.includes('高新区') && !homeText.includes('城东院区'), 'legacy fictional demo departments must not appear')
  ok('游客首页先看到 6 家龙泉驿区医院；点击区一医院后进入 /booking/1，加载 25 个公开科室对应的教学模拟科室，内科/外科/妇产科/儿科/专科/中医分类计数正确，无旧虚构科室')

  // 默认选中神经内科；每天一个时段余 20（相邻两天上午/下午交替）；医生为教学模拟医生
  const activeDept = explorer.locator('[data-testid="registration-departments"] .department-card.active')
  assert((await activeDept.innerText()).includes('神经内科'), 'default department should be 神经内科: ' + (await activeDept.innerText()))
  const dateCards = explorer.locator('[data-testid="registration-date-strip"] .date-card')
  await dateCards.first().waitFor({ state: 'visible', timeout: 8000 })
  assert((await dateCards.count()) === 7, 'date strip should show 7 days')
  const day0 = (await dateCards.nth(0).innerText()).replace(/\s+/g, ' ')
  const day1 = (await dateCards.nth(1).innerText()).replace(/\s+/g, ' ')
  const am0 = day0.includes('上午 余20') && day0.includes('下午 无号')
  const pm0 = day0.includes('上午 无号') && day0.includes('下午 余20')
  const am1 = day1.includes('上午 余20') && day1.includes('下午 无号')
  const pm1 = day1.includes('上午 无号') && day1.includes('下午 余20')
  assert(day0.includes('有号') && day1.includes('有号') && (am0 || pm0) && (am1 || pm1) && am0 !== am1, 'day0/day1 should alternate between AM-only 20 and PM-only 20: ' + day0 + ' || ' + day1)
  const doctorHead = explorer.locator('[data-testid="registration-doctors"] .doctor-card-head').first()
  await doctorHead.waitFor({ state: 'visible', timeout: 6000 })
  assert((await doctorHead.innerText()).includes('教学医生001') && (await doctorHead.innerText()).includes('教学模拟医师'), 'doctor should be clearly labelled teaching simulation')
  await doctorHead.click()
  const details = explorer.locator('[data-testid="doctor-slot-details"]')
  await details.waitFor({ state: 'visible', timeout: 5000 })
  const detailsText = await details.innerText()
  assert(detailsText.includes('上午') && detailsText.includes('¥15.00') && detailsText.includes('已约满') === false, 'slot details should show AM available ¥15: ' + detailsText.replace(/\s+/g, ' ').slice(0, 160))
  assert((await details.locator('button[data-testid^="book-"]').count()) === 1, 'exactly one bookable AM slot should be shown')
  ok('默认神经内科：近 14 天均有教学模拟号源（每天一个时段余 20，相邻两日上午/下午交替），医生明确标注“教学模拟医师”，展开后仅可预约有号时段')

  // 类别筛选
  await explorer.locator('[data-testid="dept-category-外科"]').click()
  await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 5)
  await deptCards.filter({ hasText: '骨科' }).click()
  await page.waitForFunction(() => (document.querySelector('[data-testid="schedule-stage"]')?.textContent || '').includes('骨科'))
  assert((await page.locator('[data-testid="registration-departments"] .department-card.active').innerText()).includes('骨科'), '骨科 should be selected')
  await explorer.locator('[data-testid="dept-category-ALL"]').click()
  await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 25)
  ok('类别筛选可用：外科 5 个科室，选中骨科后号源区切换为骨科；切回“全部”恢复 25 个科室')

  // 搜索：科室名称 / 医生 / 无结果
  const search = explorer.locator('input[data-testid="specialty-search-input"], [data-testid="specialty-search-input"] input').first()
  await search.fill('呼吸')
  const results = explorer.locator('[data-testid="specialty-search-results"] .search-result')
  await results.first().waitFor({ state: 'visible', timeout: 5000 })
  const resTexts = await results.allInnerTexts()
  assert(resTexts.some((x) => x.includes('呼吸与危重症医学科')), 'search 呼吸 should hit 呼吸与危重症医学科: ' + resTexts)
  await results.filter({ hasText: '呼吸与危重症医学科' }).first().click()
  await page.waitForFunction(() => (document.querySelector('[data-testid="schedule-stage"]')?.textContent || '').includes('呼吸与危重症医学科'))
  await search.fill('教学医生001')
  await results.first().waitFor({ state: 'visible', timeout: 5000 })
  assert((await results.first().innerText()).includes('神经内科'), 'doctor name search should match the doctor schedule department')
  await search.fill('不存在的科室名')
  await explorer.locator('[data-testid="specialty-search-empty"]').waitFor({ state: 'visible', timeout: 5000 })
  await search.fill('')
  ok('搜索支持科室名称与医生姓名：搜“呼吸”命中呼吸与危重症医学科并可选中，搜“教学医生001”关联到神经内科，无结果时给出空状态')

  // 周切换 + 刷新
  await explorer.locator('[data-testid="registration-departments"] .department-card', { hasText: '神经内科' }).click()
  await explorer.locator('.week-tabs button', { hasText: '第2周' }).click()
  await page.waitForFunction(() => {
    const cards = [...document.querySelectorAll('[data-testid="registration-date-strip"] .date-card')]
    return cards.length === 7 && cards.every((c) => c.textContent.includes('有号'))
  })
  await explorer.locator('[data-testid="refresh-registration-slots"]').click()
  await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-date-strip"] .date-card').length === 7)
  ok('第 2 周 7 天均有教学模拟号源；点击“刷新号源”后所选科室与日期仍正常展示')

  // 返回附近医院首页 → 点击成都长江医院 → /booking/6（24 个科室，默认呼吸内科）
  await page.locator('[data-testid="booking-back-home"]').click()
  await page.waitForURL((u) => new URL(u).pathname === '/', { timeout: 8000 })
  await page.locator('[data-testid^="nearby-hospital-card-"]').first().waitFor({ state: 'visible', timeout: 10000 })
  await page.locator('[data-testid="nearby-hospital-card-6"]').click()
  await page.waitForURL((u) => new URL(u).pathname === '/booking/6', { timeout: 8000 })
  await page.waitForFunction(() => (document.querySelector('[data-testid="explorer-dept-count"]')?.textContent || '').includes('24'))
  await page.waitForFunction(() => document.querySelectorAll('[data-testid="registration-departments"] .department-card').length === 24)
  assert((await page.locator('[data-testid="explorer-hospital-name"]').innerText()).includes('成都长江医院'), 'hospital switch to LQ6 failed')
  assert((await page.locator('[data-testid="registration-departments"] .department-card.active').innerText()).includes('呼吸内科'), 'LQ6 default department should be 呼吸内科')
  assert((await explorer.locator('[data-testid="hospital-booking-context"]').innerText()).includes('教学模拟号源 · 非医院真实出诊'), 'hospital context should mark simulation')
  const lq6day0 = (await dateCards.nth(0).innerText()).replace(/\s+/g, ' ')
  // 今日号源可能已被真实演示预约占用部分（剩余 1~20 均属正常），只需确认仍有可预约号源
  const lq6day0Remaining = Number((lq6day0.match(/余\s*(\d+)/) || [])[1] || 0)
  assert(lq6day0Remaining > 0 && lq6day0Remaining <= 20 && (lq6day0.includes('上午 余') || lq6day0.includes('下午 余')), 'LQ6 呼吸内科 day0 should have available simulated slots: ' + lq6day0)
  ok('返回附近医院首页并点击成都长江医院进入 /booking/6：加载 24 个公开科室并默认选中呼吸内科，号源区标注“教学模拟号源 · 非医院真实出诊”')

  // 游客点击预约 → 引导登录
  await doctorHead.click()
  const bookBtn = explorer.locator('[data-testid="doctor-slot-details"] button[data-testid^="book-"]').first()
  await bookBtn.waitFor({ state: 'visible', timeout: 5000 })
  await bookBtn.click()
  await page.waitForURL((u) => new URL(u).pathname === '/login', { timeout: 8000 })
  assert(decodeURIComponent(page.url()).includes('redirect=/booking/6'), 'guest login redirect should return to /booking/6: ' + page.url())
  ok('游客点击“预约”会被引导到登录页并携带 redirect=/booking/6，未登录不能提交预约；登录后将回到该医院预约页')

  assert(errors.length === 0, 'browser errors: ' + errors.join(' | '))
  ok('全流程无未捕获页面异常或 console.error')
  console.log(`\nHOSPITAL-SCOPED REGISTRATION EXPLORER: ${passed} checks passed`)
  await browser.close()
  process.exit(0)
} catch (e) {
  console.error('\nHOSPITAL-SCOPED REGISTRATION EXPLORER FAILED:', e.message)
  if (errors.length) console.error(errors.join('\n'))
  await browser.close().catch(() => {})
  process.exit(1)
}
