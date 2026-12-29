// 挂号导航整改回归（2026-12-28第二轮）：只保留内科/外科、不设全科兜底、无全部科室与旧全表；
// 分类→日期有号/无号→医生上午/下午总/余号→真实预约，随后成功刷新真实余号。
// 前置：后端8080+Vite5173，官方his_cloud为候选种子。运行会新增一条预约；结束后重置。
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
const shotDir = process.env.REG_NAV_SCREENSHOT_DIR ? path.resolve(process.env.REG_NAV_SCREENSHOT_DIR) : null
if (shotDir) fs.mkdirSync(shotDir, { recursive: true })
let passed = 0
const errors = []
function ok(message) { passed += 1; console.log(`PASS ${String(passed).padStart(2, '0')}: ${message}`) }
function assert(condition, message) { if (!condition) throw new Error(message) }
async function shot(page, name) { if (shotDir) await page.screenshot({ path: path.join(shotDir, name + '.png'), fullPage: true }) }

const browser = await chromium.launch({ executablePath, headless: true })
try {
  const context = await browser.newContext({ viewport: { width: 1500, height: 1050 }, colorScheme: 'light' })
  const page = await context.newPage()
  page.on('pageerror', (e) => errors.push(e.message))
  page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()) })
  await page.goto(BASE + '/login', { waitUntil: 'networkidle' })
  await page.locator('#login-username').fill('public01')
  await page.locator('#login-password').fill('Patient@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL(BASE + '/', { timeout: 12000 })
  const explorer = page.locator('[data-testid="registration-explorer"]')
  await explorer.waitFor({ timeout: 12000 })
  await explorer.locator('[data-testid="registration-date-strip"] .date-card').nth(0).waitFor({ timeout: 12000 })

  // ① RC3：10个一级分类来自数据库真实目录；仍无“全部科室”、无全科兜底。
  const categories = (await explorer.locator('.category-chip strong').allInnerTexts()).map((s) => s.trim())
  assert(JSON.stringify(categories) === JSON.stringify(['内科', '外科', '妇产科', '儿科', '眼科', '耳鼻咽喉科', '口腔科', '皮肤科', '中医科', '康复医学科']), `一级分类树异常: ${categories}`)
  const allDepts = (await explorer.locator('[data-testid="registration-departments"] .department-card strong').allInnerTexts()).map((s) => s.trim())
  assert(allDepts.length === 7 && allDepts[0] === '内科门诊' && allDepts.includes('心血管内科') && allDepts.includes('内分泌科'), `默认应进入内科的真实下级目录: ${allDepts}`)
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '内科›内科门诊', '默认面包屑应保留经典内科→内科门诊路径')
  const explorerText = await explorer.innerText()
  assert(!explorerText.includes('全部科室') && !explorerText.includes('全科'), '挂号导航仍有全部科室或全科入口')
  assert(await explorer.locator('.category-chip').count() === 10, '分类入口数量不是10')
  ok('①RC3十大学科一级分类均来自真实目录；默认仍落在内科→内科门诊，无“全部科室”/全科')

  // ② 内科默认日期小卡：今天/明天/后天分别按真实排班余号，其余无号。
  let cells = await explorer.locator('[data-testid="registration-date-strip"] .date-card').allInnerTexts()
  assert(cells.length === 7, `日期条应展示近7天，实际${cells.length}`)
  assert(cells[0].includes('有号') && cells[0].includes('上午 余20') && cells[0].includes('下午 无号'), `内科今天应仅上午余20: ${cells[0]}`)
  assert(cells[1].includes('有号') && cells[1].includes('上午 余20') && cells[1].includes('下午 无号'), `内科明天应仅上午余20: ${cells[1]}`)
  assert(cells[2].includes('有号') && cells[2].includes('上午 余1') && cells[2].includes('下午 无号'), `内科后天应仅上午余1: ${cells[2]}`)
  assert(cells.slice(3).every((x) => x.includes('无号') && !x.includes('余')), '内科第4~7天应显示无号且无余号')
  ok('②内科日期小卡：今天/明天上午余20，后天上午仅余1，其余无号；下午均如实显示无号')

  // ② 外科切换按真实排班刷新；再切回内科。页面上没有第二套旧排班全表或筛选。
  await explorer.locator('.category-chip', { hasText: '外科' }).click()
  await explorer.locator('.department-card', { hasText: '外科门诊' }).waitFor({ timeout: 5000 })
  cells = await explorer.locator('[data-testid="registration-date-strip"] .date-card').allInnerTexts()
  assert(cells[0].includes('有号') && cells[0].includes('下午 余10') && cells[0].includes('上午 无号'), `外科今天应仅下午余10: ${cells[0]}`)
  assert(cells[1].includes('有号') && cells[1].includes('下午 余12') && cells[1].includes('上午 无号'), `外科明天应仅下午余12: ${cells[1]}`)
  assert(cells.slice(2).every((x) => x.includes('无号') && !x.includes('余')), '外科第3~7天应无号')
  await explorer.locator('.category-chip', { hasText: '内科' }).click()
  await explorer.locator('.department-card', { hasText: '内科门诊' }).click()
  await explorer.locator('[data-testid="registration-date-strip"] .date-card').nth(0).waitFor({ timeout: 5000 })
  assert(await page.locator('.el-table').count() === 0, '公众首页仍渲染旧排班表格')
  assert(await page.locator('#all-schedules').count() === 0, '旧全表锚点仍存在')
  assert(!(await page.locator('main').innerText()).includes('查询号源并预约'), '旧“查询号源并预约”筛选全表仍可见')
  ok('②外科今天下午余10/明天余12；已彻底删除公众旧排班全表/筛选，仅保留一条分类导航路径')

  // ③ 医生卡默认收起；点开陈医生后，上午/下午两行都展示真实总号源和余号；未排班0/0不可约。
  const doctorCard = explorer.locator('[data-testid="registration-doctors"] .doctor-card').first()
  await doctorCard.waitFor({ timeout: 5000 })
  assert(await doctorCard.locator('[data-testid="doctor-slot-details"]').count() === 0, '医生号源详情不应默认展开')
  const head = doctorCard.locator('.doctor-card-head')
  const headText = (await head.innerText()).replace(/\s+/g, ' ')
  assert(headText.includes('陈医生') && headText.includes('上午 总20/余20') && headText.includes('下午 未排班') && headText.includes('有号'), `医生卡号源摘要异常: ${headText}`)
  await head.click()
  const details = doctorCard.locator('[data-testid="doctor-slot-details"]')
  await details.waitFor({ timeout: 5000 })
  const slotRows = details.locator('.slot-row')
  assert(await slotRows.count() === 2, '展开医生后应同时显示上午/下午两行')
  let rowTexts = (await slotRows.allInnerTexts()).map((x) => x.replace(/\s+/g, ' '))
  assert(rowTexts[0].includes('上午') && rowTexts[0].includes('可预约') && rowTexts[0].includes('总号源 20') && rowTexts[0].includes('剩余 20') && rowTexts[0].includes('¥15.00'), `上午号源异常: ${rowTexts[0]}`)
  assert(rowTexts[1].includes('下午 未排班') && rowTexts[1].includes('总号源 0') && rowTexts[1].includes('剩余 0') && rowTexts[1].includes('暂不可约'), `下午未排班应如实0/0不可约: ${rowTexts[1]}`)
  await shot(page, 'regnavfix-01-doctor-am-pm-slots')
  ok('③默认收起，点入陈医生后：上午总20/余20/¥15可预约；下午未排班总0/余0暂不可约')

  // 明天同样显示真实排班，再展开不串数据。
  await explorer.locator('[data-testid="registration-date-strip"] .date-card').nth(1).click()
  await doctorCard.locator('.doctor-card-head').click()
  rowTexts = (await doctorCard.locator('[data-testid="doctor-slot-details"] .slot-row').allInnerTexts()).map((x) => x.replace(/\s+/g, ' '))
  assert(rowTexts[0].includes('上午 可预约') && rowTexts[0].includes('总号源 20') && rowTexts[0].includes('剩余 20'), `明天上午应总20/余20: ${rowTexts[0]}`)
  assert(rowTexts[1].includes('下午 未排班') && rowTexts[1].includes('暂不可约'), `明天下午应未排班: ${rowTexts[1]}`)
  ok('切换日期后上午/下午号源按所选日期真实刷新，未排班不伪装可预约')

  // 从新版内科医生号源预约，仍走原真实号源池、实际就诊人和倒计时。
  await explorer.locator('[data-testid="registration-date-strip"] .date-card').nth(0).click()
  await doctorCard.locator('.doctor-card-head').click()
  await doctorCard.locator('[data-testid="doctor-slot-details"]').getByRole('button', { name: '预约', exact: true }).first().click()
  const dialog = page.locator('.el-dialog', { hasText: '确认预约' })
  await dialog.waitFor({ timeout: 8000 })
  await dialog.locator('.el-select').click()
  await page.locator('.el-select-dropdown__item:visible').first().click()
  await dialog.getByRole('button', { name: '确认预约', exact: true }).click()
  // P1-B：王建国当日已有挂号，先展示可解释的同日重复提示并确认，再进入原成功/倒计时/余号断言。
  const duplicate = page.locator('.el-dialog').filter({ hasText: '同日重复挂号提示' })
  await duplicate.waitFor({ timeout: 8000 })
  const duplicateText = await duplicate.innerText()
  assert(duplicateText.includes('王建国') && duplicateText.includes('REG-DEMO-0001') && duplicateText.includes('爽约信誉'), 'P1-B同日重复提示未展示实际就诊人/已有挂号/信誉后果')
  await duplicate.getByRole('button', { name: '已知晓，仍继续预约', exact: true }).click()
  const successDialog = page.locator('.el-dialog').filter({ hasText: '查看我的挂号' })
  await successDialog.waitFor({ timeout: 10000 })
  const successText = await successDialog.innerText()
  assert(successText.includes('预约成功，已占用 1 个号源') && successText.includes('上午'), `新版入口预约成功页异常: ${successText.slice(0, 180)}`)
  await successDialog.locator('[data-testid="cancel-countdown"]').waitFor({ state: 'visible', timeout: 8000 })
  ok('新版内科入口点击预约成功走原真实号源池，成功页保留当天退号倒计时')
  await successDialog.getByRole('button', { name: '继续预约', exact: true }).click()
  await successDialog.waitFor({ state: 'hidden', timeout: 5000 })
  const refreshed = (await explorer.locator('[data-testid="registration-date-strip"] .date-card').nth(0).innerText())
  assert(refreshed.includes('上午 余19'), `预约成功后真实余号刷新异常: ${refreshed}`)
  await shot(page, 'regnavfix-02-booked-refresh')
  ok('成功返回后内科真实上午余号20→19，来自API刷新且与窗口同池；页面无旧全表')
  assert(errors.length === 0, '浏览器异常：' + errors.join(' | '))
  ok('真实Edge新版流程无未捕获页面异常')

  // 参考截图来自手机；分类/日期条可读可横向滚动、页面本身不横向溢出，暗色正常。
  const mobileContext = await browser.newContext({ viewport: { width: 390, height: 844 }, colorScheme: 'dark' })
  await mobileContext.addInitScript(() => {
    localStorage.setItem('his.portal.preferences.v1', JSON.stringify({ language: 'zh-CN', theme: 'dark', fontSize: 'standard', elderlyMode: false }))
  })
  const mobile = await mobileContext.newPage()
  mobile.on('pageerror', (e) => errors.push('mobile: ' + e.message))
  await mobile.goto(BASE + '/', { waitUntil: 'networkidle' })
  const mobileExplorer = mobile.locator('[data-testid="registration-explorer"]')
  await mobileExplorer.locator('[data-testid="registration-date-strip"] .date-card').first().waitFor({ timeout: 12000 })
  assert(await mobile.evaluate(() => document.documentElement.dataset.theme) === 'dark', '390px移动视口未实际应用深色主题')
  const mobileMetrics = await mobile.evaluate(() => ({ inner: window.innerWidth, page: document.documentElement.scrollWidth }))
  assert(mobileMetrics.page <= mobileMetrics.inner + 1, `390px深色视口整页横向溢出: ${JSON.stringify(mobileMetrics)}`)
  assert((await mobileExplorer.locator('.category-chip').allInnerTexts()).length === 10, '移动端分类数量异常')
  await mobileExplorer.locator('.doctor-card-head').first().click()
  await mobileExplorer.locator('[data-testid="doctor-slot-details"]').waitFor({ timeout: 5000 })
  await shot(mobile, 'regnavfix-03-mobile-dark-slots')
  ok('390px深色手机：十类目录可横向滚动，默认内科日期条/上下午号源可读，整页无横向溢出')
  await mobileContext.close()
  console.log(`\nREGISTRATION EXPLORER RECTIFIED E2E: ${passed} checks passed`)
} catch (error) {
  console.error('\nREGISTRATION EXPLORER RECTIFIED E2E FAILED:', error.message)
  process.exitCode = 1
  for (const context of browser.contexts()) for (const p of context.pages()) await shot(p, 'regnavfix-failure').catch(() => {})
} finally {
  await browser.close()
}
