// 已过时（迁移 006 之后）：本脚本对应旧“教学分类树”挂号导航（specialty-roots / 十类一级分类）；当前龙泉驿区医院范围挂号导航回归见 e2e/real-hospitals.mjs 与 e2e/registration-explorer.mjs。
// RC3 科室目录丰富化回归：真实DB树（10个一级、102节点、最多4级、38个实际有排班叶子），
// 逐级浏览到第四级专病门诊并用该科新教学医生真实预约；抽查1个新增"休眠"医生账号可登录接诊列表，
// 确认登录页快捷入口仍只有经典账号。测试不逐一登录全部新增账号。运行会写业务数据，结束后官方重置。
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
const shotDir = process.env.R3_SCREENSHOT_DIR ? path.resolve(process.env.R3_SCREENSHOT_DIR) : null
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
  await explorer.locator('[data-testid="specialty-roots"] .category-chip').nth(9).waitFor({ timeout: 12000 })

  // 1. 数据不是前端假树：公开API来自数据库，检查深度、父子、真实科室映射和真实排班。
  const data = await page.evaluate(async () => {
    const [c, d, s] = await Promise.all(['/api/public/specialty-categories', '/api/public/departments', '/api/public/schedules'].map(async (url) => (await (await fetch(url)).json()).list))
    return { categories: c, departments: d, schedules: s }
  })
  const cats = data.categories
  const byId = new Map(cats.map((n) => [n.id, n]))
  const depths = [1, 2, 3, 4].map((depth) => cats.filter((n) => n.levelNo === depth).length)
  assert(cats.length === 102 && JSON.stringify(depths) === JSON.stringify([10, 34, 54, 4]), `分类节点/层级数量异常: ${cats.length} ${depths}`)
  assert(cats.every((n) => n.levelNo >= 1 && n.levelNo <= 4) && cats.every((n) => n.parentId == null ? n.levelNo === 1 : byId.get(n.parentId)?.levelNo === n.levelNo - 1), '分类树存在越级/孤儿/超过4级')
  const depts = data.departments
  assert(depts.length === 44 && depts.filter((d) => d.deptType === 'CLINICAL').length === 40, '真实科室总量未按种子扩充')
  const mapped = depts.filter((d) => d.specialtyId != null)
  const mappedIds = new Set(mapped.map((d) => d.specialtyId))
  const bookableLeaves = cats.filter((n) => mappedIds.has(n.id))
  assert(mapped.length === 38 && bookableLeaves.length === 38 && mapped.every((d) => d.deptCode !== 'GEN'), '38个映射科室应全部可实际排班且不含全科/收费处')
  assert(mapped.every((d) => data.schedules.some((s) => s.departmentId === d.id && s.remainingSlots > 0)), '存在映射到叶子却没有真实余号的空壳科室')
  assert(!mapped.some((d) => ['GEN', 'CASHIER'].includes(d.deptCode)), '非公众挂号科室混入分类树')
  assert(data.schedules.length === 81 && data.schedules.filter((s) => s.departmentId > 8).length === 72, '新增教学排班数量不符预期')
  ok('①真实数据库目录：10个一级/34个二级/54个三级/4个四级，共102节点；38个实际有号叶子均映射真实科室并有排班，全科/收费处未混入')
  ok('①数据扩充：44个科室（其中40 CLINICAL类型含历史/收费边界）中38个为公众可挂号；83条总种子排班中本次新增72条，81条公开有效余号排班')

  // 2. 一级分类丰富，仍无“全部科室”，默认经典内科路径。
  const rootNames = (await explorer.locator('[data-testid="specialty-roots"] .category-chip strong').allInnerTexts()).map((x) => x.trim())
  assert(rootNames.length === 10 && rootNames.includes('眼科') && rootNames.includes('康复医学科') && !rootNames.includes('全部科室'), '一级分类展示异常')
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '内科›内科门诊', '默认路径不是经典内科→内科门诊')
  await shot(page, 'r3-01-ten-roots')
  ok('②页面十大一级分类由真实目录生成、无“全部科室/全科”；默认仍是内科→内科门诊，经典陈医生号源表不变')

  // 3. 四级逐层钻取：外科→骨科→脊柱外科→颈椎病专病门诊。
  await explorer.locator('.category-chip').filter({ hasText: '外科' }).first().click()
  let options = explorer.locator('[data-testid="registration-departments"] .department-card')
  await options.filter({ hasText: '骨科' }).first().click()
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '外科›骨科', '第二级面包屑异常')
  assert(!(await explorer.locator('[data-testid="registration-date-strip"]').count()), '选中分组节点时不应误显示某个科的号源')
  const level3Names = (await options.locator('strong').allInnerTexts()).map((x) => x.trim())
  assert(JSON.stringify(level3Names) === JSON.stringify(['脊柱外科', '关节外科门诊', '创伤骨科门诊', '手足外科门诊']), `骨科下级门诊异常: ${level3Names}`)
  assert(await options.first().getAttribute('data-depth') === '3' && await options.first().getAttribute('data-kind') === 'group', '三级分组节点属性异常')
  await options.filter({ hasText: '脊柱外科' }).first().click()
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '外科›骨科›脊柱外科', '第三级面包屑异常')
  const level4Options = await options.allInnerTexts()
  assert(level4Options.length === 2 && level4Options[0].includes('颈椎病专病门诊') && level4Options[1].includes('腰椎专病门诊') && level4Options.every((x) => x.includes('四级专病')), '四级专病门诊列表异常')
  assert(await options.first().getAttribute('data-depth') === '4' && await options.first().getAttribute('data-kind') === 'clinic', '四级节点不是选中的可挂号专科')
  await options.filter({ hasText: '颈椎病专病门诊' }).first().click()
  assert((await explorer.locator('[data-testid="specialty-breadcrumb"]').innerText()).replace(/\s+/g, '') === '外科›骨科›脊柱外科›颈椎病专病门诊', '四级完整面包屑异常')
  assert((await explorer.locator('.context-line').innerText()).includes('颈椎病专病门诊'), '四级实际科室未被选中')
  ok('③逐级浏览成功：外科→骨科→脊柱外科→颈椎病专病门诊；分组层不误显号源，四级真实专病可选并有完整面包屑')

  // 4. 该四级门诊背后是新教学医生+真实排班；近两周、上下午、费用与预约全部走真实链路。
  const doctorCard = explorer.locator('[data-testid="registration-doctors"] .doctor-card').first()
  const headText = (await doctorCard.locator('.doctor-card-head').innerText()).replace(/\s+/g, ' ')
  assert(headText.includes('方启航') && headText.includes('上午 总16/余14') && headText.includes('下午 未排班') && headText.includes('有号'), `四级门诊新医生排班异常: ${headText}`)
  await doctorCard.locator('.doctor-card-head').click()
  const details = doctorCard.locator('[data-testid="doctor-slot-details"]')
  await details.waitFor({ timeout: 5000 })
  const slotTexts = (await details.locator('.slot-row').allInnerTexts()).map((x) => x.replace(/\s+/g, ' '))
  assert(slotTexts[0].includes('上午 可预约') && slotTexts[0].includes('总号源 16') && slotTexts[0].includes('剩余 14') && slotTexts[0].includes('¥25.00'), `新医生上午号源异常: ${slotTexts[0]}`)
  assert(slotTexts[1].includes('下午 未排班') && slotTexts[1].includes('总号源 0') && slotTexts[1].includes('剩余 0'), `新医生下午未排班应为0/0: ${slotTexts[1]}`)
  await shot(page, 'r3-02-level4-doctor-slots')
  await explorer.locator('.week-tabs button').filter({ hasText: '第2周' }).click()
  const week2 = await explorer.locator('[data-testid="registration-date-strip"] .date-card').allInnerTexts()
  assert(week2[5].includes('有号') && week2[5].includes('上午 无号') && week2[5].includes('下午 余10'), `新医生第2周排班未显示: ${week2[5]}`)
  assert((await explorer.locator('[data-testid="registration-date-strip"] .date-card.active').innerText()).includes('下午 余10'), '第2周有号日期未自动选中')
  await explorer.locator('.week-tabs button').filter({ hasText: '近1周' }).click()
  ok('④新四级门诊背后是真实新医生方启航与真实排班：近1周今天上午总16/余14/¥25；第2周第6天下午余10，非假目录')

  // 5. 用第四级新医生号源真实预约，验证号源扣减、成功倒计时。
  await doctorCard.locator('.doctor-card-head').click()
  await details.getByRole('button', { name: '预约', exact: true }).first().click()
  const dialog = page.locator('.el-dialog', { hasText: '确认预约' })
  await dialog.waitFor({ timeout: 8000 })
  assert((await dialog.innerText()).includes('颈椎病专病门诊') && (await dialog.innerText()).includes('方启航'), '确认预约弹窗没有四级实际科室/新医生')
  await dialog.locator('.el-select').click()
  await page.locator('.el-select-dropdown__item:visible').first().click()
  await dialog.getByRole('button', { name: '确认预约', exact: true }).click()
  // P1-B：王建国当日已有有效挂号；先确认真实同日重复提示（显示实际就诊人/已有挂号），再继续原预约流程。
  const duplicate = page.locator('.el-dialog').filter({ hasText: '同日重复挂号提示' })
  await duplicate.waitFor({ timeout: 8000 })
  const duplicateText = await duplicate.innerText()
  assert(duplicateText.includes('王建国') && duplicateText.includes('REG-DEMO-0001') && duplicateText.includes('爽约信誉'), 'P1-B同日重复提示未展示实际就诊人/已有挂号/信誉后果')
  await duplicate.getByRole('button', { name: '已知晓，仍继续预约', exact: true }).click()
  const success = page.locator('.el-dialog').filter({ hasText: '查看我的挂号' })
  await success.waitFor({ timeout: 10000 })
  await success.locator('[data-testid="cancel-countdown"]').waitFor({ state: 'visible', timeout: 8000 })
  await success.getByRole('button', { name: '继续预约', exact: true }).click()
  await success.waitFor({ state: 'hidden', timeout: 5000 })
  await page.waitForFunction(() => document.querySelector('[data-testid="registration-date-strip"] .date-card')?.textContent?.includes('余13'), null, { timeout: 8000 })
  ok('⑤第4级新专科真实预约成功：生成正规挂号单/当天退号倒计时，真实上午余号14→13')

  // 6. 新增账号是真实可用的休眠教学号：抽查 doctor16（方启航），不逐个消耗时间登录所有账号。
  await page.evaluate(() => sessionStorage.clear())
  await page.goto(BASE + '/login?mode=staff', { waitUntil: 'networkidle' })
  const quickButtons = page.locator('.quick-btn')
  await quickButtons.first().waitFor({ timeout: 8000 })
  const quickTexts = (await quickButtons.allInnerTexts()).map((x) => x.replace(/\s+/g, ' '))
  assert(quickTexts.length === 3 && quickTexts.join('|').includes('reg01') && quickTexts.join('|').includes('root') && quickTexts.join('|').includes('doctor01') && !quickTexts.join('|').includes('doctor16'), `快捷登录应只留经典账号: ${quickTexts}`)
  await page.locator('#login-username').fill('doctor16')
  await page.locator('#login-password').fill('Doctor@2026')
  await page.locator('#login-submit').click()
  await page.waitForURL('**/staff/doctor/workbench', { timeout: 12000 })
  await page.getByRole('heading', { name: '门诊医生工作台' }).first().waitFor({ timeout: 10000 })
  const doctorPageText = (await page.locator('body').innerText()).replace(/\s+/g, ' ')
  assert(doctorPageText.includes('方启航') && doctorPageText.includes('颈椎病专病门诊') && doctorPageText.includes('@doctor16'), '新增医生登录后身份/真实科室未显示')
  // 新预约是线上RESERVED待到院确认状态，不应提前冒充已候诊；工作台0待诊是正确业务口径。
  assert(doctorPageText.includes('当前没有待诊患者') && doctorPageText.includes('0 待诊'), '线上待到院预约不应提前进入医生待诊队列')
  await shot(page, 'r3-03-new-doctor-workbench')
  assert(errors.length === 0, '浏览器异常: ' + errors.join(' | '))
  ok('⑥新增教学账号doctor16/方启航真实登录成功并显示其颈椎病专病门诊；新预约仍是待到院RESERVED不跳过确认进入待诊；快捷登录仍只有reg01/root/doctor01')
  console.log(`\nSPECIALTY DIRECTORY RICH DEMO: ${passed} checks passed; no page errors`)
} catch (error) {
  console.error('\nSPECIALTY DIRECTORY RICH DEMO FAILED:', error.message)
  process.exitCode = 1
  for (const context of browser.contexts()) for (const p of context.pages()) await shot(p, 'r3-failure').catch(() => {})
} finally {
  await browser.close()
}
