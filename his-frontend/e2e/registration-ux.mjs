// 已过时（迁移 006 之后）：本脚本对应旧“教学分类树”挂号导航（specialty-roots / 十类一级分类）；当前龙泉驿区医院范围挂号导航回归见 e2e/real-hospitals.mjs 与 e2e/registration-explorer.mjs。
// RC4 公众挂号体验回归：分类不展示聚合余号/下级数量；切换目录保持滚动位置和页面高度；
// 模糊搜索支持部分字、跨字、少量错字及医生名，不显示汇总数字，最终仍进入真实号源表。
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
async function metrics(page) {
  return page.evaluate(() => ({
    y: Math.round(window.scrollY),
    explorerHeight: Math.round(document.querySelector('[data-testid="registration-explorer"]')?.getBoundingClientRect().height || 0),
    bodyHeight: document.body.scrollHeight,
  }))
}
// Playwright locator.click 会自动把目标滚到视口内，这不等于用户的滚动动作；这里用真实鼠标点当前可见坐标。
async function clickKeepingViewport(page, locator, label) {
  await locator.evaluate((el) => {
    const top = el.getBoundingClientRect().top + window.scrollY
    window.scrollTo(0, Math.max(0, top - 190))
  })
  await page.waitForTimeout(150)
  const before = await metrics(page)
  assert(before.y > 0, `${label}: 测试定位scrollY应>0，实际${before.y}`)
  const box = await locator.boundingBox()
  assert(box && box.y > 80 && box.y + box.height < 900, `${label}: 目标不在可见安全区 ${JSON.stringify(box)}`)
  await page.mouse.click(box.x + box.width / 2, box.y + Math.min(box.height / 2, 24))
  await page.waitForTimeout(300)
  const after = await metrics(page)
  console.log(`  [scroll] ${label}: y ${before.y}→${after.y}; explorer ${before.explorerHeight}→${after.explorerHeight}; body ${before.bodyHeight}→${after.bodyHeight}`)
  assert(Math.abs(after.y - before.y) <= 1, `${label}: 切换后滚动位置跳动 ${before.y}→${after.y}`)
  assert(Math.abs(after.explorerHeight - before.explorerHeight) <= 1 && Math.abs(after.bodyHeight - before.bodyHeight) <= 1, `${label}: 切换后页面高度变化 ${before.explorerHeight}→${after.explorerHeight}`)
  return after
}

const browser = await chromium.launch({ executablePath, headless: true })
try {
  const context = await browser.newContext({ viewport: { width: 1500, height: 900 } })
  const page = await context.newPage()
  page.on('pageerror', (e) => errors.push(e.message))
  page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()) })
  await page.goto(BASE + '/', { waitUntil: 'networkidle' })
  const explorer = page.locator('[data-testid="registration-explorer"]')
  await explorer.locator('[data-testid="specialty-roots"] .category-chip').nth(9).waitFor({ timeout: 12000 })
  await explorer.locator('[data-testid="registration-date-strip"]').waitFor({ timeout: 12000 })

  // 1. 一级分类只有名称，无“共几个门诊/共多少余号”；分组卡也只有名称/级别，无子节点数量或余号数。
  const rootTexts = (await explorer.locator('[data-testid="specialty-roots"] .category-chip').allInnerTexts()).map((x) => x.replace(/\s+/g, ' ').trim())
  assert(rootTexts.length === 10 && rootTexts.every((x) => !/\d/.test(x) && !x.includes('余') && !x.includes('个门诊') && !x.includes('下级')), `一级分类仍含聚合信息: ${rootTexts}`)
  const directoryText = (await explorer.locator('[data-testid="registration-departments"]').innerText()).replace(/\s+/g, ' ')
  assert(!/\d/.test(directoryText) && !directoryText.includes('个下级') && !directoryText.includes('个门诊') && !directoryText.includes('余'), `目录卡仍含数量/余号汇总: ${directoryText.slice(0, 250)}`)
  const dateText = await explorer.locator('[data-testid="registration-date-strip"]').innerText()
  assert(dateText.includes('余20') && dateText.includes('余1'), '具体门诊的真实日期余号不应被移除')
  const contextText = (await explorer.locator('.context-line').innerText()).replace(/\s+/g, ' ')
  assert(!/\d/.test(contextText), `已选门诊顶部仍显示聚合数字: ${contextText}`)
  await shot(page, 'rc4-01-clean-directory-no-counts')
  ok('①一级分类/分组卡不再显示门诊数、下级数、汇总余号；数字只保留在选中具体门诊的③日期卡与医生号源')

  // 2. 稳定高度 + scroll anchor：从已选内科叶子切到妇产科分组、进一步到妇科分组/叶子；再切眼科深层。
  const initialMetrics = await metrics(page)
  assert(initialMetrics.y === 0 && initialMetrics.explorerHeight > 800, `初始高度异常: ${JSON.stringify(initialMetrics)}`)
  const root = (text) => explorer.locator('[data-testid="specialty-roots"] .category-chip').filter({ hasText: text })
  const option = (text) => explorer.locator('[data-testid="registration-departments"] .department-card').filter({ hasText: text }).first()
  await clickKeepingViewport(page, root('妇产科'), '内科叶子→妇产科分组')
  await explorer.locator('[data-testid="schedule-placeholder"]').waitFor({ state: 'visible', timeout: 5000 })
  assert(!(await explorer.locator('[data-testid="registration-date-strip"]').count()), '选到分组节点后不应保留旧门诊日期')
  await clickKeepingViewport(page, option('妇科'), '妇产科→妇科分组')
  await clickKeepingViewport(page, option('妇科门诊'), '妇科分组→妇科门诊叶子')
  await explorer.locator('[data-testid="registration-date-strip"]').waitFor({ state: 'visible', timeout: 5000 })
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '妇产科›妇科›妇科门诊', '切换后新路径未生效')
  assert((await explorer.locator('.context-line').innerText()).includes('妇科门诊'), '未选中新的妇科门诊')
  await clickKeepingViewport(page, root('眼科'), '妇科门诊→眼科分组')
  await clickKeepingViewport(page, option('眼底病科'), '眼科→眼底病科分组')
  await clickKeepingViewport(page, option('眼底病门诊'), '眼底病科→眼底病门诊叶子')
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '眼科›眼底病科›眼底病门诊', '眼科深层路径未生效')
  const afterAll = await metrics(page)
  assert(afterAll.y > 0 && afterAll.explorerHeight === initialMetrics.explorerHeight && afterAll.bodyHeight === initialMetrics.bodyHeight, `连续切换后高度/滚动不稳定: 初始${JSON.stringify(initialMetrics)} 最终${JSON.stringify(afterAll)}`)
  await shot(page, 'rc4-02-stable-scroll-new-dept')
  ok(`②真实鼠标连续切换4次分类/分组/叶子：每步scrollY保持(${afterAll.y})，整个导航高度${afterAll.explorerHeight}px与页面正文高度全程不变，无跳顶`)

  // 3. 模糊搜索：跨字、中间字、少量错字、医生名均可；结果不展示汇总数字。
  const search = page.locator('[data-testid="specialty-search-input"]')
  const results = page.locator('[data-testid="specialty-search-results"] .search-result')
  const scopeText = (await page.locator('[data-testid="specialty-search-scope"]').innerText()).replace(/\s+/g, ' ')
  assert(scopeText.includes('搜索范围') && scopeText.includes('门诊名称') && scopeText.includes('所属科室路径') && scopeText.includes('医生姓名') && scopeText.includes('不搜索症状'), `搜索范围未明确标注: ${scopeText}`)

  // 用户反馈：“心”为何命中名称不含心的科室？逐条解释命中字段，区分直接与仅路径辅助。
  await page.evaluate(() => window.scrollTo(0, 0))
  await page.waitForTimeout(120)
  await search.fill('心')
  await page.locator('[data-testid="specialty-search-direct"] .search-result').first().waitFor({ timeout: 5000 })
  const directHeart = await page.locator('[data-testid="specialty-search-direct"] .search-result').evaluateAll((rows) => rows.map((row) => ({
    name: row.querySelector('strong')?.textContent?.replace(/\s+/g, ' ').trim(),
    kind: row.getAttribute('data-match-kind'), field: row.getAttribute('data-match-field'),
    text: row.textContent?.replace(/\s+/g, ' ').trim(),
    marks: [...row.querySelectorAll('mark')].map((m) => m.textContent),
  })))
  assert(directHeart.some((x) => x.name === '冠心病随访门诊' && x.kind === 'clinic' && x.marks.includes('心')), `门诊名称直接命中‘心’异常: ${JSON.stringify(directHeart)}`)
  const childDoctorHeart = directHeart.find((x) => x.name === '儿童生长发育门诊')
  assert(childDoctorHeart && childDoctorHeart.kind === 'doctor' && childDoctorHeart.field === '姚可心' && childDoctorHeart.text.includes('医生姓名') && childDoctorHeart.marks.includes('心'), `儿童生长发育门诊未说明是医生姚可心命中: ${JSON.stringify(childDoctorHeart)}`)
  const pathHeart = await page.locator('[data-testid="specialty-search-path-hits"] .search-result').evaluateAll((rows) => rows.map((row) => ({
    name: row.querySelector('strong')?.textContent?.replace(/\s+/g, ' ').trim(), kind: row.getAttribute('data-match-kind'), field: row.getAttribute('data-match-field'),
    text: row.textContent?.replace(/\s+/g, ' ').trim(), marks: [...row.querySelectorAll('mark')].map((m) => m.textContent),
  })))
  assert(!directHeart.some((x) => x.name === '糖尿病健康管理门诊'), '仅路径命中的糖尿病门诊不应混入直接命中组')
  const diabetesHeart = pathHeart.find((x) => x.name === '糖尿病健康管理门诊')
  assert(diabetesHeart && diabetesHeart.kind === 'path' && diabetesHeart.field === '糖尿病管理中心' && diabetesHeart.text.includes('所属科室路径') && diabetesHeart.marks.includes('心'), `糖尿病门诊未说明‘心’来自所属路径中心: ${JSON.stringify(diabetesHeart)}`)
  const bpHeart = pathHeart.find((x) => x.name === '高血压门诊')
  assert(bpHeart && bpHeart.field === '心血管内科' && bpHeart.text.includes('所属科室路径'), `高血压门诊未说明‘心’来自心血管内科路径: ${JSON.stringify(bpHeart)}`)
  const pathNotice = await page.locator('[data-testid="specialty-search-path-hits"] .search-group-note').innerText()
  assert(pathNotice.includes('末级门诊名和医生名都没有命中') && pathNotice.includes('糖尿病管理中心') && pathNotice.includes('不代表糖尿病属于心内科'), '路径辅助分组未解释‘中心’不是心内科')
  await shot(page, 'rc4-03-heart-search-explained')
  ok('③搜索范围明示门诊名称/所属路径/医生姓名/编码，不搜症状疾病药品；搜“心”时直接命中冠心病（名称）与儿童生长发育（医生命中：姚可心），糖尿病仅列辅助路径并标‘糖尿病管理中心’命中，不再混为一类')

  await search.fill('冠心随访')
  await results.first().waitFor({ timeout: 5000 })
  let texts = (await results.allInnerTexts()).map((x) => x.replace(/\s+/g, ' '))
  assert(texts.some((x) => x.includes('冠心病随访门诊')), `跨字搜索未命中: ${texts}`)
  assert(!/\d/.test(texts.join(' ')), `搜索结果不应展示汇总数字: ${texts}`)
  await search.fill('内分秘')
  await page.waitForFunction(() => [...document.querySelectorAll('[data-testid="specialty-search-results"] .search-result strong')].some((el) => el.textContent?.includes('内分泌门诊')), null, { timeout: 5000 })
  texts = (await results.allInnerTexts()).map((x) => x.replace(/\s+/g, ' '))
  assert(texts[0].includes('内分泌门诊'), `错字搜索应把最直接的‘内分泌门诊’排前: ${texts}`)
  await shot(page, 'rc4-03b-fuzzy-typo-search')
  await search.fill('方启航')
  await page.waitForFunction(() => document.querySelector('[data-testid="specialty-search-results"] .search-result strong')?.textContent?.includes('颈椎病专病门诊'), null, { timeout: 5000 })
  texts = (await results.allInnerTexts()).map((x) => x.replace(/\s+/g, ' '))
  assert(texts.length >= 1 && texts[0].includes('颈椎病专病门诊') && texts[0].includes('外科 › 骨科 › 脊柱外科'), `医生姓名模糊搜索/路径异常: ${texts}`)
  await search.fill('不存在的火星病')
  await explorer.locator('[data-testid="specialty-search-empty"]').waitFor({ state: 'visible', timeout: 5000 })
  assert(await results.count() === 0, '不存在查询应明确空态')
  await search.fill('方启航')
  await page.waitForFunction(() => document.querySelector('[data-testid="specialty-search-results"] .search-result strong')?.textContent?.includes('颈椎病专病门诊'), null, { timeout: 5000 })
  await results.first().click()
  await explorer.locator('[data-testid="schedule-placeholder"]').waitFor({ state: 'hidden', timeout: 5000 })
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '外科›骨科›脊柱外科›颈椎病专病门诊', '点击模糊搜索结果未进入正确四级门诊')
  assert((await search.inputValue()) === '', '点击搜索结果后应清空搜索回到号源')
  const finalDate = await explorer.locator('[data-testid="registration-date-strip"]').innerText()
  assert(finalDate.includes('上午 余14') && finalDate.includes('下午 无号'), `搜索跳转后未显示对应真实日期余号: ${finalDate}`)
  await shot(page, 'rc4-04-search-jump-to-real-slots')
  ok('③模糊搜索实测：中间字“冠心随访”命中四级门诊、错字“内分秘”命中内分泌门诊、医生名“方启航”直达其四级门诊；无结果有空态，点击后只展示该门诊真实余14号')
  assert(errors.length === 0, '浏览器异常: ' + errors.join(' | '))
  ok('真实Edge无未捕获页面异常/console.error')
  console.log(`\nREGISTRATION UX COUNTS/SCROLL/FUZZY: ${passed} checks passed`)
} catch (error) {
  console.error('\nREGISTRATION UX COUNTS/SCROLL/FUZZY FAILED:', error.message)
  process.exitCode = 1
  for (const context of browser.contexts()) for (const p of context.pages()) await shot(p, 'rc4-registration-failure').catch(() => {})
} finally { await browser.close() }
