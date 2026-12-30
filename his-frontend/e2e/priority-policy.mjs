// P2 FR-23 优待政策真实Edge回归：初始可能类型→必须填写模拟申请+本人声明→立即自动通过→独立就诊人→改选保留REPLACED→撤回/持久化/隔离。
// 运行前后端8080/5173已启动、使用种子账号public01/public02并finally清理其优待记录，不修改种子其它数据。
import { execFileSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { chromium } from 'playwright-core'
const BASE=process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const MYSQL=process.env.HIS_MYSQL || 'D:/soft/mysql-8.0.27-winx64/bin/mysql.exe'
const CHROME=process.env.CHROME_PATH || 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'
const OUT=process.env.E2E_PRIORITY_SCREENSHOT_DIR ? path.resolve(process.env.E2E_PRIORITY_SCREENSHOT_DIR) : path.resolve(process.cwd(),'../docs/screenshots/priority-policy')
const SCREENS=OUT
fs.mkdirSync(SCREENS,{recursive:true})
const logs=[],errors=[]
const ok=m=>{logs.push('PASS '+m);console.log('PASS',m)}
const assert=(v,m)=>{if(!v)throw new Error(m);ok(m)}
const sql=s=>execFileSync(MYSQL,['-u','root','-h','127.0.0.1','-P','3306','--default-character-set=utf8mb4','-N','-B','-e','USE his_cloud; '+s],{env:{...process.env,MYSQL_PWD:'123456'},encoding:'utf8'}).trim()
function cleanup(){sql('DELETE FROM patient_priority_event WHERE actor_account_id IN (1,2); DELETE FROM patient_priority_application WHERE applicant_account_id IN (1,2);')}
const browser=await chromium.launch({executablePath:CHROME,headless:true})
function watch(p){p.on('pageerror',e=>errors.push('pageerror '+e.message));p.on('console',m=>{if(m.type()==='error')errors.push('console '+m.text())})}
async function publicLogin(p,u,pw){await p.goto(BASE+'/login',{waitUntil:'networkidle'});await p.locator('#login-username').fill(u);await p.locator('#login-password').fill(pw);await p.locator('#login-submit').click();await p.waitForURL(BASE+'/',{timeout:15000})}
async function openAccount(ctx){const p=await ctx.newPage();watch(p);await publicLogin(p,'public01','Patient@2026');await p.goto(BASE+'/account',{waitUntil:'networkidle'});await p.locator('[data-testid="priority-section"]').waitFor();await p.locator('[data-testid="priority-patient-1"]').waitFor();return p}
const section=p=>p.locator('[data-testid="priority-section"]')
const card=(p,id)=>p.locator(`[data-testid="priority-patient-${id}"]`)
async function openApply(p,pid,code){await p.locator(`[data-testid="priority-apply-${pid}-${code}"]`).click();await p.locator('[data-testid="priority-dialog"]').waitFor()}
async function fillApply(p,text,confirm=true){await p.locator('textarea[data-testid="priority-statement"]').fill(text);if(confirm)await p.locator('[data-testid="priority-confirm"] .el-checkbox__inner').click();}
async function shot(p,name,full=true){await p.waitForTimeout(3300);if(full)await p.evaluate(()=>window.scrollTo(0,0));await p.waitForTimeout(250);await p.screenshot({path:SCREENS+'/'+name,fullPage:full})}
try{
 cleanup()
 const ctx=await browser.newContext({viewport:{width:1440,height:1180}});const p=await openAccount(ctx)
 assert((await section(p).locator('.priority-kicker').innerText()).includes('P2 · FR-23'),'账户页新增优待政策教学模拟信息栏（P2 FR-23）')
 assert((await section(p).innerText()).includes('提交即自动通过 · 无工作人员审核'),'信息栏明确提交即自动通过、无工作人员审核')
 assert((await section(p).innerText()).includes('不减免挂号或医疗费用'),'信息栏明确不联动收费减免/不改变排队号源')
 assert(await p.locator('[data-testid^="priority-patient-"]').count()===2,'个人信息处按名下两名实际就诊人分别展示优待信息')
 for(const [id,name] of [[1,'王建国'],[2,'王小雨']]){const c=card(p,id);assert((await c.innerText()).includes(name)&&(await c.innerText()).includes('尚未选择'),`${name}初始显示尚未选择`);assert(await c.locator('.policy-option').count()===4,`${name}显示4种可能可享受的优待类型`);assert((await c.locator('.policy-grid').innerText()).includes('教学模拟'),`${name}类型均标为教学模拟`)}
 await shot(p,'01-account-priority-initial.png')
 // 必须填申请才能选：前端验证 + 后端校验
 await openApply(p,1,'SENIOR_CARE')
 let dialog=p.locator('[data-testid="priority-dialog"]');assert((await dialog.innerText()).includes('老年关爱优待（教学模拟）')&&(await dialog.innerText()).includes('提交后立即自动通过'),'点击老年类型打开对应模拟申请，展示条件与自动通过说明')
 await p.locator('[data-testid="priority-submit"]').click();await p.locator('.el-message').filter({hasText:'请至少填写4个字的模拟申请说明'}).waitFor();assert(await card(p,1).locator('[data-testid="priority-current"]').count()===0,'空申请不能选择类型，仍为未选择')
 await fillApply(p, '本人年满六十周岁，自愿提交教学模拟申请。', false)
 await p.locator('[data-testid="priority-submit"]').click();await p.locator('.el-message').filter({hasText:'请先勾选本人声明'}).waitFor();assert(await card(p,1).locator('[data-testid="priority-current"]').count()===0,'未确认本人声明不能申请')
 await p.locator('[data-testid="priority-confirm"] .el-checkbox__inner').click();await shot(p,'02-priority-application-dialog.png',false)
 await p.locator('[data-testid="priority-submit"]').click();await dialog.waitFor({state:'hidden',timeout:10000});await card(p,1).locator('[data-testid="priority-current"]').waitFor({timeout:10000})
 let c1=card(p,1),t1=await c1.innerText();assert(t1.includes('老年关爱优待（教学模拟）')&&t1.includes('当前生效')&&t1.includes('自动通过时间'),'提交后无需工作人员审核：当前类型立即显示为老年关爱且为自动通过')
 assert(t1.includes('本人年满六十周岁，自愿提交教学模拟申请。')&&t1.includes('申请号：PRI'),'当前信息展示申请说明与申请号')
 assert(await card(p,2).locator('[data-testid="priority-current"]').count()===0,'王建国选择不影响王小雨')
 // 第二患者独立申请
 await openApply(p,2,'CHILD_CARE');await fillApply(p,'该就诊人未满14周岁，由账号持有人代为提交模拟申请。');await p.locator('[data-testid="priority-submit"]').click();await p.locator('[data-testid="priority-editor"], [data-testid="priority-dialog"]').first().waitFor({state:'hidden',timeout:10000}).catch(()=>{});await card(p,2).locator('[data-testid="priority-current"]').waitFor({timeout:10000});assert((await card(p,2).innerText()).includes('儿童关爱优待（教学模拟）'),'王小雨独立提交儿童关爱模拟申请并自动通过')
 await shot(p,'03-two-patients-priority-approved.png')
 // 改选旧类型替代并保留历史
 await openApply(p,1,'HONOR_CARE');assert((await p.locator('[data-testid="priority-dialog"]').innerText()).includes('提交后将替换当前类型“老年关爱优待（教学模拟）”'),'改选前提示将替换当前类型')
 await fillApply(p,'本人为退役军人，自愿声明并申请荣誉关爱模拟类型。');await p.locator('[data-testid="priority-submit"]').click();await p.locator('[data-testid="priority-dialog"]').waitFor({state:'hidden',timeout:10000});await p.waitForFunction(()=>document.querySelector('[data-testid="priority-patient-1"] [data-testid="priority-current"]')?.textContent?.includes('荣誉关爱优待'))
 c1=card(p,1);assert((await c1.innerText()).includes('荣誉关爱优待（教学模拟）'),'改选荣誉关爱后立即生效并替换当前类型');const hist=c1.locator('[data-testid="priority-history-1"]');assert(await hist.count()===1,'改选保留申请记录入口');await hist.locator('summary').click();let ht=await hist.innerText();assert(ht.includes('儿童')===false&&ht.includes('本人为退役军人')&&ht.includes('本人年满六十周岁')&&ht.includes('已改选替代')&&ht.includes('自动通过'),'历史显示两条申请、旧申请已改选替代且声明原文保留')
 await shot(p,'04-priority-replaced-history.png')
 // 刷新持久化
 await p.reload({waitUntil:'networkidle'});await card(p,1).locator('[data-testid="priority-current"]').waitFor();assert((await card(p,1).innerText()).includes('荣誉关爱')&&(await card(p,2).innerText()).includes('儿童关爱'),'刷新后两个实际就诊人的当前选择仍持久化')
 // 撤回：确认框
 await card(p,2).locator('[data-testid="priority-withdraw-2"]').click();await p.locator('.el-message-box').waitFor();assert((await p.locator('.el-message-box').innerText()).includes('王小雨')&&(await p.locator('.el-message-box').innerText()).includes('历史记录会保留'),'撤回前显示本人/策略/保留历史确认');await p.locator('.el-message-box__btns .el-button--primary').click();await p.waitForFunction(()=>!document.querySelector('[data-testid="priority-patient-2"] [data-testid="priority-current"]'));assert((await card(p,2).innerText()).includes('尚未选择'),'确认撤回后当前类型清除');const hist2=card(p,2).locator('[data-testid="priority-history-2"]');assert(await hist2.count()===1,'撤回后历史记录仍保留');
 await shot(p,'05-priority-withdrawn.png')
 // 另一账号隔离
 const ctx2=await browser.newContext({viewport:{width:1440,height:1050}});const p2=await ctx2.newPage();watch(p2);await publicLogin(p2,'public02','Member@2026');await p2.goto(BASE+'/account',{waitUntil:'networkidle'});await p2.locator('[data-testid="priority-section"]').waitFor();assert(await p2.locator('[data-testid^="priority-patient-"]').count()===1,'public02仅见自己一个实际就诊人');let o2=await p2.locator('[data-testid="priority-section"]').innerText();assert(o2.includes('李梅')&&!o2.includes('王建国')&&!o2.includes('王小雨')&&!o2.includes('本人为退役军人'),'public02界面不显示public01患者、申请声明或历史');assert((await p2.locator('.current-policy').count())===0,'public02本人未选择无当前政策');await ctx2.close()
 // 数据库最终状态
 assert(sql("SELECT GROUP_CONCAT(CONCAT(patient_id,':',policy_code,':',status) ORDER BY id) FROM patient_priority_application")==='1:SENIOR_CARE:REPLACED,2:CHILD_CARE:WITHDRAWN,1:HONOR_CARE:APPROVED','DB最终保留3条历史记录：王建国老年REPLACED/荣誉APPROVED，王小雨儿童WITHDRAWN')
 assert(sql('SELECT COUNT(*) FROM patient_priority_event')==='5','DB最终5条自动通过/替代/撤回审计事件与3条申请一致')
 if(errors.length)throw new Error('browser errors '+JSON.stringify(errors))
 ok('全程无pageerror/console.error');fs.writeFileSync(OUT+'/02-ui-priority-policy.log',logs.join('\n')+'\nALL PASS '+logs.length+'\n','utf8');console.log('P2_UI_ALL_PASS',logs.length)
 await ctx.close()
}catch(e){console.error('FAIL',e.stack);logs.push('FAIL '+e.stack);fs.writeFileSync(OUT+'/02-ui-priority-policy.log',logs.join('\n')+'\nERRORS '+JSON.stringify(errors)+'\n','utf8');process.exitCode=1}
finally{try{cleanup()}catch(e){console.error('cleanup failed',e);process.exitCode=1};await browser.close()}
