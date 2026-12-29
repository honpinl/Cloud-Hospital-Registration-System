// 规则说明浮层交互回归：同页互斥、外部点击/×/Esc、键盘、路由清理、390px底部卡片。
// 运行前：后端8080/前端5173已启动；可用 BASE / E2E_SCREENSHOT_DIR 覆盖。
import fs from 'node:fs'
import path from 'node:path'
import { chromium } from 'playwright-core'
const BASE=process.env.HIS_WEB_BASE || 'http://127.0.0.1:5173'
const OUT=process.env.E2E_SCREENSHOT_DIR ? path.resolve(process.env.E2E_SCREENSHOT_DIR) : path.resolve(process.cwd(),'../docs/screenshots/rule-tips')
const CHROME=process.env.CHROME_PATH || 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'
fs.mkdirSync(OUT,{recursive:true})
const logs=[];const errors=[];const ok=m=>{logs.push('PASS '+m);console.log('PASS',m)}
const assert=(v,m)=>{if(!v)throw new Error(m);ok(m)}
const eq=(a,b,m)=>{if(JSON.stringify(a)!==JSON.stringify(b))throw new Error(`${m}: ${JSON.stringify(a)} != ${JSON.stringify(b)}`);ok(m)}
const browser=await chromium.launch({executablePath:CHROME,headless:true})
try{
 const ctx=await browser.newContext({viewport:{width:1360,height:940}});const p=await ctx.newPage();p.on('pageerror',e=>errors.push(e.message));p.on('console',m=>{if(m.type()==='error')errors.push(m.text())})
 const panels=()=>p.locator('.rule-tip-panel');const btn=(id)=>p.locator(`[data-testid="${id}"]`)
 const openIds=async()=>p.locator('.rule-tip-btn[aria-expanded="true"]').evaluateAll(els=>els.map(e=>e.getAttribute('data-testid')))
 const count=async()=>panels().count()
 await p.goto(BASE+'/',{waitUntil:'networkidle'});await p.locator('.p1b-home-rules').waitFor({timeout:10000})
 assert(await count()===0&&(await openIds()).length===0,'初始页面没有规则浮层展开')
 const ids=['rule-duplicate-home','rule-attendance-home','rule-credit-public-home','rule-replacement-home']
 for(let i=0;i<ids.length;i++){
   await btn(ids[i]).click();await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1)
   eq(await openIds(),[ids[i]],`点击第${i+1}个规则：只展开当前按钮(${ids[i]})`)
   assert(await count()===1,`同一页面仅1个规则浮层（第${i+1}个）`)
   eq(await btn(ids[i]).getAttribute('aria-expanded'),'true','当前按钮aria-expanded=true')
   for(let j=0;j<i;j++)eq(await btn(ids[j]).getAttribute('aria-expanded'),'false',`先前第${j+1}个按钮aria-expanded已恢复false`)
 }
 const panelText=await panels().first().innerText();assert(panelText.includes('非患者原因替诊')&&panelText.includes('教学候选'),'最后只剩替诊说明，内容与当前按钮对应');assert(!panelText.includes('同日重复挂号'),'前一浮层内容未残留')
 await p.screenshot({path:OUT+'/01-home-single-tip-after-four-clicks.png',fullPage:false});ok('连续点击四个规则按钮后的桌面截图：仅一张替诊说明')
 // 点击面板内部不应关闭
 await panels().first().locator('li').first().click();assert(await count()===1,'点击浮层内部不关闭')
 // 点空白处关闭
 await p.mouse.click(20,900);await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);eq(await openIds(),[],'点击浮层以外区域后关闭，全部aria-expanded=false')
 await btn(ids[0]).click();await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);await p.mouse.click(20,900);await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);ok('重新打开重复挂号后点击外部也能关闭')
 // Esc关闭且焦点回原按钮
 await btn(ids[1]).click();await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);await p.keyboard.press('Escape');await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);eq(await p.evaluate(()=>document.activeElement?.getAttribute('data-testid')),ids[1],'Escape关闭后焦点回到触发按钮')
 // 原按钮切换
 await btn(ids[0]).click();await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);await btn(ids[0]).click();await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);assert(await count()===0,'再次点击原触发按钮可收起（保留切换行为）')
 // x按钮
 await btn(ids[3]).click();await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);await panels().first().locator('button[aria-label="关闭规则说明"]').click();await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);ok('浮层内×按钮仍可关闭')
 // 键盘打开
 await btn(ids[0]).focus();await p.keyboard.press('Enter');await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);assert((await openIds()).join()===ids[0],'键盘Enter可打开规则浮层');await p.keyboard.press('Escape');await p.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);ok('键盘Esc可关闭')
 await ctx.close()
 // 登录态：同一种kind的两个实例（首页信誉规则）也互斥
 const ctx2=await browser.newContext({viewport:{width:1360,height:940}});const p2=await ctx2.newPage();p2.on('pageerror',e=>errors.push(e.message));p2.on('console',m=>{if(m.type()==='error')errors.push(m.text())})
 await p2.goto(BASE+'/login',{waitUntil:'networkidle'});await p2.locator('#login-username').fill('public01');await p2.locator('#login-password').fill('Patient@2026');await p2.locator('#login-submit').click();await p2.waitForURL(BASE+'/',{timeout:15000});await p2.locator('[data-testid="home-credit-summary"]').waitFor({timeout:10000})
 const b=id=>p2.locator(`[data-testid="${id}"]`)
 assert(await b('rule-credit-home').count()===1&&await b('rule-credit-public-home').count()===1,'登录后首页出现同kind的两处信誉规则入口（我的信誉条+公共规则栏）')
 await b('rule-credit-home').click();await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);assert(await b('rule-credit-home').getAttribute('aria-expanded')==='true'&&await b('rule-credit-public-home').getAttribute('aria-expanded')==='false','打开第一处信誉规则，第二处同名规则保持关闭')
 await b('rule-credit-public-home').click();await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);assert(await b('rule-credit-home').getAttribute('aria-expanded')==='false'&&await b('rule-credit-public-home').getAttribute('aria-expanded')==='true','再次点击同名规则的第二实例：第一实例关闭，全页仍仅一张')
 const txt=await p2.locator('.rule-tip-panel').innerText();assert(txt.includes('规则来自当前后端生效配置'),'切换后仍为有效规则面板');await p2.screenshot({path:OUT+'/02-login-same-kind-single.png',fullPage:false});ok('登录态同kind双实例截图：只保留第二处打开')
 await p2.mouse.click(10,400);await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);ok('登录态点击外部关闭')
 // 其他页面也使用同一公共组件：我的挂号4个入口
 await p2.goto(BASE+'/my-registrations',{waitUntil:'networkidle'});await p2.locator('[data-testid="rule-attendance-registrations"]').waitFor({timeout:10000})
 await p2.locator('[data-testid="rule-attendance-registrations"]').click();await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);await p2.locator('[data-testid="rule-credit-registrations"]').click();await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);assert(await p2.locator('[data-testid="rule-attendance-registrations"]').getAttribute('aria-expanded')==='false'&&await p2.locator('[data-testid="rule-credit-registrations"]').getAttribute('aria-expanded')==='true','我的挂号页规则入口同样互斥，仅当前展开');await p2.mouse.click(8,300);await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);ok('我的挂号页外部点击关闭')
 // 路由切换清理
 await p2.locator('[data-testid="rule-duplicate-registrations"]').click();await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===1);await p2.locator('.portal-brand').click();await p2.waitForURL(BASE+'/',{timeout:10000});await p2.locator('.p1b-home-rules').waitFor();eq(await p2.locator('.rule-tip-panel').count(),0,'打开浮层后路由跳转：旧页浮层卸载，不带到/叠到新页');eq(await p2.locator('.rule-tip-btn[aria-expanded="true"]').count(),0,'路由切换后新页无残留aria-expanded=true')
 // 移动端窄屏：单一底部卡片不溢出
 await p2.setViewportSize({width:390,height:844});await p2.reload({waitUntil:'networkidle'});await p2.locator('.p1b-home-rules').waitFor({timeout:10000});await p2.locator('[data-testid="rule-replacement-home"]').click();await p2.locator('.rule-tip-panel').waitFor();const geo=await p2.locator('.rule-tip-panel').evaluate(el=>{const r=el.getBoundingClientRect();return {left:r.left,right:r.right,top:r.top,bottom:r.bottom,w:r.width,h:r.height,vw:innerWidth,vh:innerHeight,scrollW:el.scrollWidth,clientW:el.clientWidth,docW:document.documentElement.scrollWidth}});console.log('MOBILE_GEO',JSON.stringify(geo));assert(geo.left>=11&&geo.right<=geo.vw-11&&geo.bottom<=geo.vh-11,'390px打开右下替诊规则：单张底部卡片左右均在视口内，不顶出屏幕');assert(geo.scrollW<=geo.clientW+1,'移动端浮层文本不横向溢出');assert(geo.docW<=390,'移动端打开浮层后整页无横向溢出');await p2.screenshot({path:OUT+'/03-mobile-single-bottom-sheet.png',fullPage:false});ok('390px移动端单卡片截图')
 await p2.mouse.click(5,150);await p2.waitForFunction(()=>document.querySelectorAll('.rule-tip-panel').length===0);ok('390px移动端点击卡片外部关闭')
 await ctx2.close()
 if(errors.length)throw new Error('browser errors '+JSON.stringify(errors))
 ok('全程无pageerror/console.error')
 fs.writeFileSync(OUT+'/rule-tip-ui.log',logs.join('\n')+'\nALL PASS '+logs.length+'\n','utf8');console.log('RULE_TIP_UI_ALL_PASS',logs.length)
}catch(e){console.error('FAIL',e.stack);errors.push(e.message);logs.push('FAIL '+e.stack);fs.writeFileSync(OUT+'/rule-tip-ui.log',logs.join('\n')+'\nERRORS '+JSON.stringify(errors)+'\n','utf8');process.exitCode=1}
finally{await browser.close()}
