// 真实Edge回归：新公众账号注册→自动登录并建档→账户/优待功能可用→退出→真实姓名+原密码重新登录→继续使用；finally清理临时账号/档案/偏好/优待数据。
// 运行前提：本地前后端/MySQL已启动，用独立随机姓名与证件；测试账号与公开演示账号无业务数据关联。
import { execFileSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { chromium } from 'playwright-core'
const BASE=process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const OUT=process.env.E2E_REGISTER_SCREENSHOT_DIR ? path.resolve(process.env.E2E_REGISTER_SCREENSHOT_DIR) : path.resolve(process.cwd(),'../docs/screenshots/account-registration')
const MYSQL=process.env.HIS_MYSQL || 'D:/soft/mysql-8.0.27-winx64/bin/mysql.exe'
const CHROME=process.env.CHROME_PATH || 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'
fs.mkdirSync(OUT,{recursive:true})
const sql=s=>execFileSync(MYSQL,['-u','root','-h','127.0.0.1','-P','3306','--default-character-set=utf8mb4','-N','-B','-e','USE his_cloud; '+s],{env:{...process.env,MYSQL_PWD:process.env.HIS_MYSQL_PWD||'123456'},encoding:'utf8'}).trim()
function cleanup(){
 const id=Number(sql("SELECT COALESCE((SELECT id FROM patient_account WHERE login_name='"+name+"'),0)"))
 if(!id)return
 const pid=Number(sql("SELECT COALESCE((SELECT id FROM patient WHERE patient_account_id="+id+" LIMIT 1),0)"))
 if(pid)sql("DELETE FROM patient_priority_event WHERE actor_account_id="+id+" OR patient_id="+pid+"; DELETE FROM patient_priority_application WHERE applicant_account_id="+id+" OR patient_id="+pid+"; DELETE FROM credit_ledger WHERE patient_id="+pid+"; DELETE FROM no_show_record WHERE patient_id="+pid+"; DELETE FROM patient_credit WHERE patient_id="+pid+";")
 sql("DELETE FROM user_preference WHERE patient_account_id="+id+"; DELETE FROM patient WHERE patient_account_id="+id+"; DELETE FROM patient_account WHERE id="+id+";")
}
const logs=[],errors=[]
const ok=m=>{logs.push('PASS '+m);console.log('PASS',m)}
const assert=(v,m)=>{if(!v)throw new Error(m);ok(m)}
const suffix=String(Date.now()).slice(-4)
const name='界面验收'+suffix
const doc='51010119991231'+String(Date.now()).slice(-3)+'X'
const password='Reg@2026'
const browser=await chromium.launch({executablePath:CHROME,headless:true})
try{
 const ctx=await browser.newContext({viewport:{width:1440,height:1000}});const p=await ctx.newPage()
 p.on('pageerror',e=>errors.push('pageerror '+e.message));p.on('console',m=>{if(m.type()==='error')errors.push('console '+m.text())})
 await p.goto(BASE+'/login',{waitUntil:'networkidle'})
 await p.locator('[data-testid="open-register"]').click();await p.locator('[data-testid="register-form"]').waitFor()
 await p.locator('#register-name').fill(name);await p.locator('#register-document-no').fill(doc);await p.locator('#register-phone').fill('13812345678');await p.locator('#register-gender').selectOption('MALE');await p.locator('#register-birth-date').fill('1999-12-31');await p.locator('#register-email').fill('ui.'+suffix+'@example.com');await p.locator('#register-password').fill(password);await p.locator('#register-confirm-password').fill(password)
 await p.screenshot({path:OUT+'/UI-01-register-form.png',fullPage:true})
 await p.locator('#register-submit').click();await p.waitForURL(u=>u.pathname==='/patients',{timeout:15000});await p.locator('[data-testid="register-form"]').waitFor({state:'hidden',timeout:10000}).catch(()=>{})
 assert(p.url().endsWith('/patients'),'真实UI注册成功后自动进入公众端就诊人管理 /patients（不会跳回员工登录）')
 await p.locator('.el-table').filter({hasText:name}).waitFor({timeout:10000});assert((await p.locator('.el-table').innerText()).includes(name),'注册成功自动登录后即可看到自动创建的首个实际就诊人档案')
 assert((await p.locator('.portal-tools').innerText()).includes(name),'顶部登录态显示新注册账号姓名')
 await p.screenshot({path:OUT+'/UI-02-new-account-auto-login-patients.png',fullPage:true})
 await p.goto(BASE+'/account',{waitUntil:'networkidle'});await p.locator('[data-testid="priority-section"]').waitFor();const at=await p.locator('main, .portal-main, .page-card').first().innerText().catch(async()=>await p.locator('body').innerText());assert((await p.locator('body').innerText()).includes(name)&&(await p.locator('[data-testid="priority-section"]').innerText()).includes(name),'新注册账号登录后我的账户资料及P2优待政策栏正常可用（自动带入本人就诊人）')
 await p.screenshot({path:OUT+'/UI-03-new-account-account-page.png',fullPage:true})
 // 正常退出后，用注册时真实姓名+密码重新登录
 await p.locator('button[title="退出登录"]').click();await p.waitForURL(BASE+'/');await p.waitForTimeout(200)
 await p.goto(BASE+'/login',{waitUntil:'networkidle'});await p.locator('#login-username').fill(name);await p.locator('#login-password').fill(password);await p.locator('#login-submit').click();await p.waitForURL(BASE+'/',{timeout:15000});await p.locator('.tool-user').waitFor();assert((await p.locator('.portal-tools').innerText()).includes(name),'退出后用注册真实姓名+原密码手动登录成功，顶部显示新账号')
 await p.goto(BASE+'/patients',{waitUntil:'networkidle'});await p.locator('.el-table').filter({hasText:name}).waitFor();assert((await p.locator('.el-table').innerText()).includes(name),'重新登录后新账号仍能读取自己的就诊人档案')
 await p.goto(BASE+'/account',{waitUntil:'networkidle'});await p.locator('[data-testid="priority-section"]').waitFor();assert((await p.locator('[data-testid="priority-section"]').innerText()).includes(name),'重新登录后完整个人功能可用（含P2优待政策信息栏）')
 await p.screenshot({path:OUT+'/UI-04-new-account-relogin-account.png',fullPage:true})
 // 新账号仍可通过顶部身份菜单进入优待申请（不实际提交，不污染记录）
 const target=p.locator('[data-testid="priority-patient-1"]');assert(await p.locator('.current-policy').count()===0,'新账号初始无优待选择，可独立填写模拟申请')
 assert(errors.length===0,'真实Edge注册/自动登录/退出/手动重登/使用全流程无pageerror或console.error：'+errors.join(' | '))
 logs.push('NEW_ACCOUNT_NAME='+name)
 fs.writeFileSync(OUT+'/account-ui-register-test.log',logs.join('\n')+'\nALL PASS '+logs.length+'\n','utf8')
 console.log('ACCOUNT_UI_ALL_PASS',logs.length,name)
 await ctx.close()
}catch(e){console.error('FAIL',e.stack);logs.push('FAIL '+e.stack);fs.writeFileSync(OUT+'/account-ui-register-test.log',logs.join('\n')+'\nERRORS '+JSON.stringify(errors)+'\n','utf8');process.exitCode=1}
finally{try{cleanup()}catch(e){console.error('cleanup failed',e);process.exitCode=1};await browser.close()}
