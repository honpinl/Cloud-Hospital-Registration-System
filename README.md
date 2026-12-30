# 东软云医院挂号系统——正式工程（四人最终整合基线）


> **组员确认入口（2026-12-29）**：本次定版为 **P1-B教学阶段验收通过**，基于远端`main`（保留张鹏飞AP-01药品目录维护）整合 RC1–RC5 导航/搜索与 P1-B 取号签到/同日提示/爽约信誉/替诊/ROOT医技维护，并补规则公开与个人信誉可见性。先看[交付与验收材料汇总](./docs/p1b-acceptance-20261229/README.md)（含截图、结果日志、确认步骤）。  
> 注意：文末保留不同时间的阶段说明，其中较早的“待验收/尚未实现”只代表当时历史状态；当前状态以本提示及验收材料为准。所有规则参数仍是教学候选默认，待业务负责人正式确认；非生产系统。
>
> **最新范围锁定（2026-12-29，迁移 006；2026-12-30 更新首页与我的挂号位置查看）**：医院范围锁定 **成都市龙泉驿区、二级乙等及以上（6 家）**，预约挂号已基于这些医院的官方公开科室实现；公众端登录后首页为 **“离你最近的医院”**（定位后按直线距离排序并在地图上标出“我的位置”，点击医院才进入 `/booking/:hospitalId` 预约挂号页，按所选医院加载科室与教学模拟号源）；“我的挂号”新增 **“就诊位置”列与“查看位置”弹窗**，可直接查看已预约科室的官网公开楼栋/楼层/区域、位置说明、来源与高德导航（未公开则明确提示不编造房号）。医生、排班与号源仍为教学模拟虚构数据，不代表医院真实出诊；详见 4.12、4.13 与 [docs/成都真实医院参考数据说明.md](./docs/成都真实医院参考数据说明.md)。
>
> **评审整改（2026-12-29）：** 已按李陈继/胡开鑫反馈修复定时结算事务代理、替诊接受状态守卫、退费异常并发、医保令牌校验顺序、冷启动假无号、替诊枚举中文展示、ROOT角色菜单缺项与原API冒烟适配；详见[PR2评审整改说明](./docs/PR2评审整改说明.md)。因本机仅有JDK17，本文的Java21要求与`-Djava.version=17`验证口径严格区分。

> 依据：《东软云医院挂号系统-需求优先级与开发路线图》V1.1 第 9.1 节「胡开鑫（项目负责人 / 公共底座 / 挂号收费 / 公众端）」、《立项与分工表》V1.1、《命名与模型约定》V1.2、《角色权限矩阵》V1.2、《需求规格说明书》V1.1。
> 本工程已完成 **R-01 工程基线确认 / D2-01 正式工程脚手架 / 公共底座 / 患者与号源 / 挂号收费主线 / 公众端 H5 / 收费-退费-凭据**，并在种子数据中提供医技、处方、退药样例。2026-12-28 张鹏飞正式药房三方整合包到达后，范天辰已将其正式药房实现与范天辰医生域共同并入本工程：医生工作台/接诊/病历/处方、收费域、李陈继医技/AI、张鹏飞新版六页签药房工作台（含药品目录维护）均已落地，四人最终整合与实测结果见文末及个人工作区新版复验报告。
> 李陈继职责的 **医技域（FR-30/31、BR-07/18）与 P1 受控 AI 就医问答助手（FR-34）** 已在团队 2026-12-28 更新后的工程上重新合入：`tech-orders` / `tech-items` 接口、医技工作台、公开 AI 助手、`PortalLayout` 挂载与 `ai.*` 词条均已落地；开立/作废分别调用收费域 `SettlementAppService.createPendingSettlement` / `cancelPendingByVoidedSource`；详见 `docs/李陈继-医技域与AI助手交付说明.md`。
> 张鹏飞职责的 **药房药库域（FR-32 发药 / BR-08 退药两阶段 / FR-33 入库与库存调整 / AP-01 药品目录维护已确认归药房管理员）** 已在本工程落地：`/api/staff/pharmacy/**`、`/api/staff/drugs/**`、`/api/staff/stock-flows` 接口、新版六页签药房工作台（含药品目录维护）（`pharmacy.workbench` 真实页面）、`pharmacy.*` 词条与药房表 CHECK 约束均已合入团队 2026-12-28 最新基线，详见 `docs/张鹏飞-药房药库域正式工程交付说明.md`。
> **范天辰职责的门诊医生域（FR-29/30）亦在最终整合中完整保留**：医生待诊/接诊工作台、六字段病历、处方开立/作废、嵌入官方医技开单；`OutpatientAppService`/`PrescriptionAppService`、Mapper与方法已适配新版团队基线及新版药房VO。张鹏飞原包不含此域，不能按其提示直接覆盖；本次合并后真实跨域15项、医生E2E6项及全部回归通过。
>
> **发布冻结标识：`P0-R1-20261228`。** 2026-12-28四人确认当时基线；随后已按正式`init-db.bat`、`start-backend.bat`、`start-frontend.bat`在官方`his_cloud`完成干净环境全链彩排并恢复种子。该标签为课程实训P0阶段提交版本，不代表生产就绪；**后续P1-A与RC1–RC5是独立候选，不回写或移动该标签**。

> **P1-A加分项候选（2026-12-28晚，分支`p1a/20261228`；历史阶段）**：在P0-R1的深色表格热修`1a8df0d…`之上实现FR-13退号截止提示/当日实时倒计时、FR-35身份证模拟读卡、FR-36医保卡（演示）成功/失败读卡与一次性授权、FR-37病历/医技申请/处方本地草稿、FR-19模拟短信发送记录与公众通知页、FR-17退费进度/预计24h模拟到账/异常复核队列、FR-16模拟位置指引；FR-34知识库审校升至`1.1.0`（20条双语）。**P1-A当时schema为25张表**，新增`refund_exception`、`sms_notification`及`settlement.simulated_arrival_at`；后续RC3增加`specialty_category`，**当前RC5为26张表**。所有读卡/短信/退款仍为教学模拟，不接真实设备、运营商、医保、银行或资金；不代表P1已获团队正式验收，详见`docs/P1-A加分项实现与验收说明.md`。

> **挂号导航RC3（历史阶段）：四级教学科室目录＋模拟医生扩充（P1-A后的第一项任务继续迭代，2026-12-28晚）**：按用户建议把丰富演示数据和自动化测试强度分开。新增数据库`specialty_category`自关联目录树（**最多4级、102节点：10/34/54/4**）与`department.specialty_id`映射；当前**10个一级分类**（内科/外科/妇产科/儿科/眼科/耳鼻咽喉科/口腔科/皮肤科/中医科/康复医学科）、**38个实际有排班的可挂号叶子**，混合2/3/4级分支（如外科→骨科→脊柱外科→颈椎病专病门诊）。新增**36个教学模拟医生**doctor04…doctor39（统一Doctor@2026）、36个教学科室、72条真实排班；医生角色共39启用（含仅历史回归的doctor01），员工总记录46。每个可挂号叶子背后都有实际医生和排班，19个仅目录预留叶子明确“暂未开放”不可点，不假造有号。
>
> **账号策略**：快捷登录仍只保留经典账号（员工reg01/root/doctor01，公众public01/public02），新账号不在快捷入口；其余36个账号+科室路径存仅本地`模拟医生账号密码_仅本地.txt`，不进仓库/发布包。自动化不逐一跑重复全流程：代表性休眠号doctor16/方启航真实登录+全量36个口令快验通过。RC2的深色语义面/字号偏好、无“全部科室”/无全科兜底/无旧公众排班全表继续保留。验证：前端构建1810模块、Maven71/71、目录E2E7/7、原导航9/9、深色字号5/5、P1全链16/16、API32/32、主题4/4、冒烟ALL PASSED。详见`docs/挂号导航科室目录扩充说明.md`；RC2整改见`docs/挂号导航优化说明.md`（历史）。**RC3为待验收候选，不并入任何旧zip、不移动旧标签。**

> **挂号导航RC4（历史阶段）：搜索、稳定滚动与去目录噪声（2026-12-28晚）**：按用户体验反馈，父级分类/分组卡不再显示“几个门诊、几个下级、汇总余号”，数字只保留在选中具体门诊的③日期/医生号源；选科不再被浏览器夹回顶部：固定导航区历史最大高度、分组时用等高说明占位并保持scrollY。收费挂号端新增统一前端模糊匹配`utils/fuzzySearch.ts`（部分字、跨字按序、英文词首、≥3字少量错漏字；不冒充拼音/语义搜索）：公众挂号导航新增科室/医生搜索；收费员号源查询、窗口挂号的患者/排班选择器、挂号单、患者、收费单、凭据及管理员员工列表均接入；所有业务写入仍是真实ID/真实排班，无后端/schema改动。真实Edge新增4/4+7/7，全部旧回归通过，最终构建1811模块。详见`docs/挂号导航搜索与滚动体验说明.md`；旧RC1–RC3均为历史阶段。

> **P1-B阶段验收通过（2026-12-29，教学候选口径）**：以P1B-RC2可见性版本为对象，验收加固了替诊“接受/拒绝/人工跟进”告知单行锁与条件状态更新，真实并发接受只占1号、并发跟进只关闭1次且不覆盖；适配旧E2E先验证FR-14同日提示再继续。PR评审整改后再次实测：Maven clean test71/71、仓库原p1-api-smoke.py32/32、P1B API32、并发2、规则/信誉UI9、挂号导航9；另通过审查专项HTTP6组、真实Edge整改UI6组，前端1823模块。此前验收全量回归日志保留，新的整改细节见`docs/PR2评审整改说明.md`。形成验收标签`P1B-ACCEPTED-20261229`。**仅课程教学阶段验收，不替代业务规则确认/生产验收**。详见`../../05_范天辰_工作区/05_交付与验收/P1B-RC2验收-20261229/验收报告.md`。

> **P1-B规则公开与信誉可见性（P1B-RC2，2026-12-29，同一分支）**：用户反馈后端已有信誉机制但自己看不到分数/规则。新增游客可读/公开规则`GET /api/public/p1b/rules`与统一可点击`RuleInfoButton`；首页Hero下方、我的挂号、我的账户同步显示登录本人分数/受限/恢复/流水，账户按实际就诊人显示；游客不显示个人分数、未登录信誉API401。首页4规则、账户/我的挂号/替诊/收费挂号/收费替诊均接入按钮，数值来自后端生效政策并标注教学候选。真实Edge新UI9/9、挂号UX5/5回归、前端构建1822模块。详见`docs/P1-B规则公开与信誉可见性说明.md`。

> **P1-B剩余项教学候选（2026-12-29，分支`feat/p1b-remaining-20261229`）**：在RC5后新增FR-15独立取号/签到、FR-14按实际就诊人同日重复提示确认、FR-10爽约信誉扣分/限制/就诊恢复、FR-18更高等级替诊告知选择与拒绝人工跟进、FR-28仅ROOT的医技项目目录维护。schema新增7表共33表。**全部规则参数是p1b_policy教学默认值，须业务正式确认，不是P-08/P-09/P-13已确认口径**；药品目录/排班价格维护仍未授权。API32项/真实Edge新UI7项通过，P1全链16/16通过，Maven71/71、前端构建1818模块。详见`docs/P1-B剩余项实现说明.md`；此前RC5降为历史阶段。 

> **挂号导航RC5（历史阶段）：搜索命中可解释（2026-12-28晚）**：用户搜“心”时发现糖尿病健康管理门诊等名称不含“心”。核实：心律失常/冠心病门诊由门诊名直接命中；儿童生长发育由医生姚可心命中；糖尿病健康管理由所属路径“糖尿病管理中心”的“心”（中心）命中，并非心脏语义。现搜索框常驻标注范围（门诊名称/所属路径/医生姓名/门诊编码，不搜症状疾病药品）；结果分“直接命中”和“仅所属路径辅助命中”，逐条显示命中字段/明确字并高亮。真实Edge搜“心”回归5/5通过，其余旧回归全通过；仅前端，无schema变更。详见`docs/挂号导航搜索解释说明.md`。

## 1. 工程结构（三模块 + 双端口）

```
shixun/
├─ start-mysql.bat               启动项目 MySQL 8.0.27（root/123456，3306）
├─ his/                          ← 正式工程（Git 仓库）
│  ├─ pom.xml                    父 POM（打包 pom，聚合 his-common、his-server）
│  ├─ his-common/                模块 1：公共底座（RestBean、统一枚举、BusinessException）
│  ├─ his-server/                模块 2：Spring Boot 4.2.1 后端，端口 8080
│  │  ├─ src/main/java/com/neusoft/his/
│  │  │  ├─ auth/               令牌会话、认证拦截、@RequireRole / @RequirePublic、AuthContext
│  │  │  ├─ domain/             领域实体（状态只能经业务方法迁移）
│  │  │  ├─ handler/            TechOrderHandler 策略接口与 Check/Lab/Treatment 三类结果校验实现
│  │  │  ├─ ai/                 P1 受控 AI 问答组件（知识库/脱敏/限流/可选 LLM_RAG，无 Mapper）
│  │  │  ├─ mapper/ + resources/mapper/*.xml   原生 MyBatis Mapper（17 个 XML）
│  │  │  ├─ app/                应用服务（事务边界；含 TechOrderAppService / TechItemAppService）
│  │  │  ├─ controller/         /api/staff/** 与 /api/public/** 控制器（含 TechOrderController / TechItemController / PublicAiQaController）
│  │  │  ├─ dto/ vo/            Command 与 VO
│  │  │  └─ support/            密码哈希、脱敏、单号、双语提示、角色菜单白名单
│  │  └─ src/main/resources/    db/schema.sql（当前33张表，RC3起新增specialty_category，P1-B新增7张业务表）、db/data.sql（种子数据）、ai/knowledge-base.json（20 条审定知识）
│  ├─ his-frontend/              模块 3 之外的前端工程：Vue 3.5 + Vite 6 + TS + Pinia + Vue Router + Element Plus + vue-i18n，端口 5173
│  ├─ scripts/                   api-smoke.py（团队范围 35 项接口断言）、tech-ai-smoke.py（李陈继范围 91 项）、concurrency-test.py（50 并发抢最后 1 号）
│  ├─ docs/                      公共接口清单、交付验收记录、AI 接入说明、李陈继交付说明、E2E 截图
│  ├─ init-db.bat / start-backend.bat / start-frontend.bat
└─ tools/                        JDK/Maven/MySQL/IDEA/draw.io（环境说明.md）
```

**“三模块”** = 父 POM + `his-common` + `his-server`；**“双端口”** = 后端 API `8080` + 前端 Web `5173`（Vite 通过 `/api` 代理到 8080）。

## 2. 技术基线核对（R-01 / D2-01）

| 约定 | 落位 |
|---|---|
| Java 21 / Spring Boot 4.2.1 | **当前远端main及PR父POM为`java.version=21`**（含AP-01依赖版本）；正式构建请用JDK21。本次整改机仅有JDK17，因此本地验证显式使用`mvn -Djava.version=17 clean test`并如实标注为命令行覆盖，不把覆盖测试说成JDK21实测。 |
| 原生 MyBatis | `mybatis-spring-boot-starter 4.1.0`，Mapper 接口 + 同名 XML，未使用 MyBatis-Plus |
| MySQL 8 | `his_cloud` 库，当前P1-B **33张表**（P0/P1-A历史25张，RC3新增分类树`specialty_category`，P1-B新增7张业务表），utf8mb4，含 CHECK 约束（余号、库存不为负）与唯一约束 |
| 统一响应 | `com.neusoft.his.common.RestBean<T>`，真实字段仅 `list`、`totalCount`、`msg`、`status`，无 `success()` 静态方法 |
| 分层 | Controller（接收/校验/返回）→ AppService（权限、用例编排、事务）→ 领域对象（状态与规则）→ Mapper（持久化） |
| 状态迁移 | `Registration.markPaid/cancel/accept/complete`、`Settlement.pay/refund/cancel`、`TechOrder.markPaid/voidUnpaid/startExecution/saveResultDraft/complete/validateRefundable/markRefunded`、`Prescription.markPaid/voidUnpaid/markRefunded/markReturned`、`ReturnOrder.completeRefund`；Controller 与 SQL 不直接改状态 |
| API 前缀 | 公众端 `/api/public/**`，员工端 `/api/staff/**`；两类令牌互不通用 |
| 前端约定 | `<script setup lang="ts">`、`src/locales/zh-CN.ts` / `en-US.ts`、`usePreferenceStore`/`useAuthStore`、`meta.type` 语义的角色菜单（`admin.*`/`cashier.*`/`doctor.workbench`/`tech.workbench`/`pharmacy.workbench`） |
| 主题与字号 | `html[data-theme="dark"]`、`html[data-font-size="standard|large|extra_large"]`、`html.elder-mode`，CSS 变量 `--color-*`、`--font-size-*` |
| 本地偏好键 | `his.portal.preferences.v1`（仅语言/主题/字号/老年模式），令牌存 `sessionStorage`，不写密码/证件号 |
| 金额与快照 | Java `BigDecimal` + MySQL `DECIMAL(10,2)`；`charge_item`、医技/处方明细保存名称、单价快照 |

## 3. 快速启动

> 先确认 MySQL 8.0.27 已启动并监听3306（由本机环境提供，不随源码包附带数据库程序）。

1. **初始化/重置演示数据**：双击 `his/init-db.bat`（按当前schema重建 `his_cloud` 33张表并写入P1-B种子；任何测试后都可重跑恢复）。当前P1-B种子含44科室/102分类节点/38可实际挂号叶子、46员工记录（39启用门诊医生，含36个新教学模拟医生doctor04–doctor39）、83条排班；全科历史仅保留在旧回归，不开放公众新挂号。
2. **启动后端**：双击 `his/start-backend.bat`，或 `java -jar his-server/target/his-server-1.0.0.jar`（8080）。
3. **启动前端**：双击 `his/start-frontend.bat`，或 `cd his-frontend && npm run dev`（5173）。
   - `init-db.bat`按`HIS_MYSQL`环境变量→相对`tools`→本机`D:\soft`→PATH顺序定位`mysql.exe`，无需旧`his1\tools`目录；自动化可传`--no-pause`。脚本会重建当前`his_cloud`演示表，执行前先确认可重置。
   - `start-backend.bat`优先使用`JAVA_HOME`的Java；当前远端main/PR POM要求Java21，正式构建请用JDK21。本机仅有JDK17时可用`mvn -Djava.version=17 clean test/package`覆盖做验证（不改变POM要求）；jar不存在时脚本先构建。当前单测**71/71项**，历史P0的67项是旧口径。
4. 浏览器打开：
   - 公众端：<http://127.0.0.1:5173/>
   - 员工端：<http://127.0.0.1:5173/staff/login>
   - 局域网手机访问：`http://<本机IP>:5173/`（Vite 已监听 `0.0.0.0`）

### 演示账号

| 端 | 登录名 | 密码 | 身份 |
|---|---|---|---|
| 公众端 | `public01` | `Patient@2026` | 王建国（名下就诊人：王建国、王小雨） |
| 公众端 | `public02` | `Member@2026` | 李梅（默认英文、大字号） |
| 员工端 | `reg01` | `Cashier@2026` | 挂号收费员（王芳） |
| 员工端 | `root` | `Root@2026` | 系统管理员（仅系统管理，不能办业务） |
| 员工端 | `doctor01` / `doctor02` / `doctor03` | `Doctor@2026` / `Doctor2@2026` / `Doctor3@2026` | 门诊医生（工作台由范天辰实现；医技开单接口与 `TechOrderEditor.vue` 已提供） |
| 员工端 | `check01` / `lab01` / `treat01` | `Check@2026` / `Lab@2026` / `Treat@2026` | 检查/检验/处置医生（已接入李陈继的「医技工作台」） |
| 员工端 | `pharm01` | `Pharma@2026` | 药房管理员（工作台由张鹏飞实现） |
| 员工端 | `reg_disabled` | `Cashier@2026` | 停用账号，用于验证停用不可登录 |

> **当前账号口径**：员工登录的快捷按钮仍只保留`reg01`/`root`/`doctor01`三个经典账号，不代表系统只有这些岗位。`check01`/`lab01`/`treat01`/`pharm01`均为真实可用账号，须手动输入上表账号密码；药房岗位是“药房管理员／药师”，不是开处方的门诊医生。另有36个新教学模拟医生`doctor04`…`doctor39`，统一演示口令`Doctor@2026`，完整映射只存工作区外本地`模拟医生账号密码_仅本地.txt`，不进仓库/发布包。当前启用员工46条记录（含停用测试号）、39位启用门诊医生；真实角色共7类：ROOT、挂号收费员、门诊医生、检查医生、检验医生、处置医生、药房管理员。

### 种子数据中的联调样例（挂号单 1，王建国，已缴费待诊）

- 医技：`TO-DEMO-0001` 胸部CT **待缴费**（医生已选“模拟线上”）；`TO-DEMO-0002` 血常规 已缴费待执行且**未开始执行**（可退，需后果告知）；`TO-DEMO-0003` 清创缝合 **已开始执行**（不可退）。
  - 医技工作台演示：用 `check01` / `lab01` / `treat01` 登录自动进入「医技工作台」。默认 `lab01` 可对 `TO-DEMO-0002` 走“保存草稿 → 开始执行 → 正式提交并完成”；`treat01` 可对已开始的 `TO-DEMO-0003` 直接提交正式结果。`TO-DEMO-0001` 需收费员先收费后才进入检查科待办。
  - 医生开立/作废申请要求挂号单处于 `IN_CONSULTATION`（由范天辰接诊域提供）；如提前联调，可先用 SQL 将 `registration.id=1` 临时置为 `IN_CONSULTATION`（`scripts/tech-ai-smoke.py` 在存在 mysql 客户端时自动执行并恢复）。
- 处方：`RX-DEMO-0001` **待缴费**（已选现金）；`RX-DEMO-0002` 已缴费待发药（可直接退费）；`RX-DEMO-0003` 已发药且药房已核收退药单 `RO-DEMO-0001`（收费员按退药单联动退费）。
  - 药房工作台演示：用 `pharm01` 登录自动进入「药房工作台」。「待发药」可见 `RX-DEMO-0002`（感冒清热颗粒 ×1，库存 60 盒）→ 发药并扣减库存（60→59、流水 `发药出库 -1`）；「退药核收」填写原因核收 → 回补库存 59→60、生成「待退费」退药单 `RO-…`，处方仍已发药；再由收费员在「退费办理」按退药单联动退费（收费单 `REFUNDED`、退药单 `COMPLETED`、处方 `RETURNED`）；「库存与入库调整」可做入库/盘盈盘亏调整（调整后库存不得为负）；「库存流水」可追溯全部流水。`RX-DEMO-0001` 待缴费不能发药。
- 排班 `id=7` 余号保留为 1，用于 50 并发抢号验证（运行并发脚本或演示后请重置数据）。

## 4. 已实现功能（胡开鑫职责）

### 4.1 公共底座与权限
- 员工登录 / 当前身份 / 退出；公众注册 / 登录 / 退出、资料维护、改密、展示偏好持久化。
- 忘记密码（教学演示）：登录页公众端/员工端均提供“忘记密码？”入口，凭登录名直接设置新密码（无需短信/邮箱验证码，仅用于教学演示，请勿用于生产）；重置成功后旧密码立即失效并注销该账号已有登录会话。接口：`POST /api/public/auth/forgot-password`、`POST /api/staff/auth/forgot-password`。
- 启用/停用账号校验（每次请求重新读取账号状态与角色，停用或角色调整立即生效）；公众令牌与员工令牌通道隔离；越权请求在业务方法执行前被拦截且无副作用。
- ROOT：员工账号列表/新增/编辑/启用停用/重置密码；角色菜单维护（白名单编码）；科室只读；审计日志只读分页（无修改/删除接口）。
- 统一业务异常与中英文提示（`Accept-Language` / `X-Language`）；未知异常不泄露堆栈。
- 全流程审计日志 `business_log`：创建、支付、退号、退费、告知确认、退药退费、凭据邮件模拟、账号管理等；记录操作人、时间、前后状态、金额、原因、备注。

### 4.2 患者与号源
- 窗口患者建档、查档（姓名/手机号/档案号/证件类型/证件号）；证件号+类型唯一；支持身份证、护照、其他；窗口患者可不绑定公众账号。
- 公众端维护本人及名下就诊人（只能访问本人管理的就诊人）。
- 排班号源查询（科室/医生/日期/时段），只返回启用排班且日期不早于今天；窗口端与公众端共享同一号源池。
- 页面与接口对证件号、手机号、邮箱脱敏展示。

### 4.3 挂号、退号与到院
- 窗口挂号：有挂号费 → `WAIT_PAY` 并通过统一入口 `SettlementAppService.createPendingSettlement` 生成唯一挂号费待收费单与明细；免费号 → `WAIT_CONSULTATION`。
- 线上预约：`PUBLIC_SELF_SERVICE` → `RESERVED`，只占号、**不生成线上应付款**（BR-11）。
- 到院确认/现场缴费（收费员）：`RESERVED` 有费 → 生成挂号费收费单并收取 → `WAIT_CONSULTATION`；免费号直接确认到院。
- 退号（BR-05）：待缴费不可退；已接诊/完成/已退号不可退；仅“预约日前”或“挂号成功后 5 分钟内（含）”可退；成功释放 1 个号源且只释放一次（`remaining_slots < total_slots` 守卫 + 行锁），排队号作废；已缴挂号费在同一事务按原收费单退费。
- 挂号单详情与列表返回 `canCancel`、`cancellableUntil`（当前可退截止时间）、收费单/凭据信息。
- 排队号在排班行锁内按序号生成并有 `(schedule_id, queue_no)` 唯一约束。

### 4.4 收费、退费与凭据
- 待收费单统一创建入口：`SettlementAppService.createPendingSettlement(CreateSettlementCommand, ...)`，按 `(source_type, source_id)` 幂等；挂号域（挂号费）、门诊医生域（开立医技申请/处方后）在各自落库事务内调用；收费员端不提供自由建单入口，避免脱离来源单据收费（BR-03）。
- 收费：基于系统生成的待收费单整单收费；金额取收费单/来源单据系统值；`selectedPaymentMethod`（选定）与 `paymentMethod`（实际）分开记录；医技/处方必须已有医生选定方式，收费员改选必须勾选“已重新征询患者并获同意”并填写原因，否则拒绝（BR-18）；**改选只写实际支付方式与改选原因，不覆盖医生原选定方式及选定人/时间**；挂号费由收费员询问后选择（P-23 暂定口径，界面不声称已最终确认）。
- 未缴费来源作废后的收费单取消：`SettlementStatus.CANCELLED` + `Settlement.cancel(...)`。医技申请/处方由医生 `voidUnpaid`（`WAIT_PAY → VOIDED`，仅开立医生本人）后，同事务调用 `SettlementAppService.cancelPendingByVoidedSource` 将待收费单 `WAIT_PAY → CANCELLED`；也提供 `POST /api/staff/settlements/{id}/cancel`（要求来源单据已作废/取消）。已收费不能取消，只能走退费；取消不生成退费、不生成凭据。
- 收费后联动：挂号费 → 挂号单待诊；医技 → 待执行；处方 → 待发药；写业务日志；默认生成 `PAPER` 纸质凭据（`receipt`）。
- 退费：挂号费走退号联动；医技以 `started_at` 实际开始执行事实判断可退，且必须完成后果告知确认（FR-12/BR-10）；未发药处方可整单退；已发药处方必须凭药房核收的 `return_order(WAIT_REFUND)` 联动退费，同一事务完成收费单 `REFUNDED`、退药单 `COMPLETED`、处方 `RETURNED`；每张收费单只全额退一次，不新建负收费单。
- 凭据：按条件查询收费/退费凭据、明细、所选与实际支付方式；电子版凭据按邮箱模拟发送并记录（`ELECTRONIC` / `SIMULATED_SENT`），无邮箱或格式错误被拒绝。
- 重复收费：收费单行锁 + 状态守卫，第二次提交返回 `409` 业务拒绝，不重复生成凭据与日志。

### 4.5 公众端（Vue 3 H5，适老/双语/主题/字号；RC5现行）
- 界面风格参照 `../东软云医院挂号系统-交互原型.html`：青绿主色（#0c7c76/#0d9488）、白色吸顶导航栏、左右分栏登录页（左侧品牌头图 + 右侧“公众用户 / 院内员工”双页签 + 演示账号快捷登录）、首页 Hero 与“门诊一日·五步”旅程卡、页脚演示说明。
- 页面：挂号首页（由数据库分类树生成的10个一级分类；按最多4级逐层选到具体门诊，再选近两周日期、上下午与医生）、登录/注册、我的挂号（退号规则/截止时间/退号）、费用与凭据（明细/凭据/所选与实际支付方式）、模拟短信通知、就诊人管理、我的账户、显示偏好。
- 公众挂号导航RC3–RC5：目录来自真实科室/排班而非旧全量排班表，38个叶子有真实号源、空目录只展示不可挂号；父级分类不展示汇总门诊数/下级数/余号，只保留具体门诊日期及医生的真实号源数字；切换分类保持页面高度/滚动位置；新增门诊名称/所属路径/医生姓名/编码模糊搜索，结果明确“直接命中”或“仅所属路径辅助命中”及具体命中字段/高亮字。详见`docs/挂号导航科室目录扩充说明.md`、`docs/挂号导航搜索与滚动体验说明.md`、`docs/挂号导航搜索解释说明.md`。
- 中英双语：公众端全部页面、按钮、状态、支付方式、错误提示；员工端同样具备中英词条。
- 浅色/深色主题、三档字号、老年友好模式（更大字号与控件）；游客偏好存本地 `his.portal.preferences.v1`，登录后读写 `user_preference` 并跨端同步。
- 响应式布局，手机/PC 共用同一工程与页面。

### 4.6 员工端页面（RC5现行）
- 界面参照交互原型的员工工作台：深色青蓝侧边栏（品牌、当前角色卡、菜单、当前账号与“公众服务/退出”）、吸顶标题栏（角色与科室、当前用户、退出登录）。
- 挂号收费员：号源查询、患者建档查档、窗口挂号与退号（含到院缴费）、收费办理（明细/支付方式/改选留痕/凭据）、退费办理（医技告知/未发药处方/退药单联动、模拟退费进度与异常复核）、凭据查询（电子版模拟发送）。**当前收费支持三种方式：模拟现金、模拟线上、医保卡（演示）**；医生先选定，收费员改选必须勾选重新征询确认并填原因，医保卡收费需120秒一次性成功模拟读卡授权；均为教学模拟，不接真实支付/医保。
- RC4搜索：号源查询、窗口挂号患者/排班选择器、挂号单、患者、收费单、凭据及管理员员工列表均已接入统一前端模糊搜索（部分字、跨字、≥3字少量错漏字）；不改变真实ID写入或权限过滤。
- ROOT：员工账号管理、角色菜单维护、审计日志。
- 医技角色（检查/检验/处置医生）：登录后直达 `/staff/tech/workbench`「医技工作台」（李陈继实现）。仅见本科室、本类型、已缴费待执行申请；可保存草稿、记录开始执行、提交正式结果、只读查看已完成记录与操作留痕；草稿不向门诊医生展示。
- 药房管理员：登录后直达 `/staff/pharmacy/workbench`「药房工作台」（张鹏飞实现）。6 个页签：待发药（发药并扣减库存）、退药核收（核验并接收退回药品，必填原因）、退药单（待退费/已完成进度）、库存与入库调整（入库、盘盈/盘亏调整，库存不得为负）、库存流水（只追加、可按类型/关键字筛选）；卡片可展开操作留痕；药品目录维护（AP-01 已确认归药房管理员，可新增/改价/启停，不改库存与历史价格快照）。
- 门诊医生（范天辰实现）：登录后直达 `/staff/doctor/workbench`，可查看本人待诊、接诊、保存/修改六字段病历、开立或作废未缴处方；诊次页嵌入官方 `TechOrderEditor.vue` 可开立/作废医技申请、查看正式完成结果。医生菜单、默认登录跳转、中英词条与真实路由均已接入最终基线。

### 4.7 李陈继集成：医技域与 P1 AI 助手

- **医技域（FR-30/31、BR-07/18）**：`TechItem` 字典校验（启动时校验 6 条种子）；`TechOrder`/`TechOrderItem`、三类 Handler（检查/检验/处置结果模板校验）、`TechOrderAppService`、`TechItemAppService`、`TechOrderController`、`TechItemController`。
  - 接口：`POST /api/staff/tech-orders`（开立并在同一事务调用 `SettlementAppService.createPendingSettlement` 生成 `WAIT_PAY` 收费单+明细）、`POST /api/staff/tech-orders/{id}/void`（调用 `TechOrder.voidUnpaid` 后经 `cancelPendingByVoidedSource` 同步 `settlement=CANCELLED` 并记录 `cancelReason/cancelledAt`）、`POST /{id}/start-execution`、`PUT /{id}/result-draft`、`POST /{id}/complete`、`GET /worklist`、`GET /api/staff/tech-orders?registrationId=`、`GET /{id}`、`GET /{id}/logs`、`GET /{id}/refund-eligibility`、`GET /api/staff/tech-items`（只读，无 FR-28 写接口）。
  - 状态与边界：`WAIT_PAY → WAIT_EXECUTE → COMPLETED`；`startedAt/startedBy` 记录实际开始执行事实，不新增状态；草稿不改状态、不写 `startedAt`、对门诊医生恒为 `null`；完成要求已 `startedAt` 且完成后只读；退费只允许 `WAIT_EXECUTE` 且 `startedAt == null`。
  - 收费联动：收费成功由 `SettlementAppService.pay` 调 `TechOrder.markPaid()`；退费由 `SettlementAppService.refund` 校验告知确认后调 `TechOrder.markRefunded(operatorId, reason, now)` 并清空草稿、写 `refundedAt/refundedBy/refundReason`；医技侧只读提供退费资格。
  - 数据库：在更新后的 `schema.sql` 中为 `tech_order` 增补 `draft_saved_at/draft_saved_by`、`voided_at/voided_by`、`refunded_at/refunded_by/refund_reason`（`data.sql` 兼容）。
- **P1 受控 AI 就医问答（FR-34）**：`POST /api/public/ai/qa`（游客/公众均可用，无 `@RequirePublic`，无业务表/Mapper 依赖）。
  - 离线知识库 `resources/ai/knowledge-base.json`（**20条双语条目，`knowledgeVersion=1.1.0`**；P1-A完成逐条自审：修订支付三方式及读卡授权、退号倒计时、到院真实流程、退费进度/异常复核、位置指引、适老说明等，新增`notifications.simulated`模拟短信条目与`NOTIFICATIONS`白名单；关键词检索 TopK≤3；紧急/涉医/提示注入/隐私/代办固定拒答；无命中安全兜底）；审校台账见个人工作区`P1-A加分项验收-20261228/AI知识库V1.1.0审校记录.md`。
  - 隐私与安全：`AiPrivacyMasker` 外发模型前脱敏手机号/证件号/银行卡/邮箱；`AiRateLimiter` 每客户端默认 10 次/分钟（超限返回 `RestBean.status=429`，HTTP 仍 200）；输入空/超 300 字返回 `status=400`；可选 `LLM_RAG` 默认关闭，异常/超时/非法输出/伪造引用降级为 `KNOWLEDGE_BASE`。
  - 前端：`src/api/public/ai.ts` 仅调 `/api/public/ai/qa`；`components/PortalAiAssistant.vue` 挂载在 `PortalLayout.vue` `<main>` 后（仅公众端）；白名单路由 `SCHEDULE_SEARCH→/`、`MY_REGISTRATIONS→/my-registrations`、`PREFERENCES→/preferences`；关闭即清空会话，不写 `localStorage`/`sessionStorage`；`zh-CN.ts`/`en-US.ts` 已补齐 `ai.*`、`tech.*`、`doctor.*`、枚举与日志词条。
  - 配置：`app.ai.*`（`llm-enabled` 默认 false、`base-url`/`api-key`/`model` 默认空、超时/限流/TopK 可调）；不配置密钥即可离线运行，不新增 Maven 模块/端口/表。

### 4.8 张鹏飞集成：药房药库域（FR-32 / BR-08 / FR-33 / AP-01）

- **发药（FR-32）**：`POST /api/staff/pharmacy/prescriptions/{id}/dispense`。仅 `WAIT_DISPENSE` 且收费单 `PAID`；发药前按药品汇总需求并全量校验库存，任一不足整单拒绝、不生成发药记录、不扣减任何库存；成功后生成 `DispenseRecord`（`DSP` 号）、按 `drugId` 升序行锁 + `compareAndSetStock` 扣减库存并写 `DISPENSE_OUT` 流水、处方 `WAIT_DISPENSE → DISPENSED`、写日志 `DISPENSE`。
- **退药两阶段（BR-08）**：`POST /api/staff/pharmacy/prescriptions/{id}/return`（`{reason}` 必填 ≤200 字）为一阶段：仅 `DISPENSED` 且无退药单；核验原发药记录与已收费单后回补库存、写 `RETURN_IN` 流水、生成 `WAIT_REFUND` 退药单（`RO` 号）；**处方保持 `DISPENSED`、收费单保持 `PAID`，药房不退款**。二阶段由收费员调用既有 `POST /api/staff/return-orders/{id}/refund` 完成三单联动（收费单 `REFUNDED`、退药单 `COMPLETED`、处方 `RETURNED`）；药房管理员调用退费接口 403。
- **入库与库存调整（FR-33）**：`POST /api/staff/drugs/{id}/inbound`（`{quantity, reason}`，1～99999 正整数、原因必填）、`POST /api/staff/drugs/{id}/adjust`（`{signedQuantityChange, reason}`，非零整数，调整后库存为负整笔拒绝）；行锁 + CAS 更新，写 `INBOUND`/`ADJUST_INCREASE`/`ADJUST_DECREASE` 流水与日志。
- **查询**：`GET /api/staff/pharmacy/prescriptions`、`/{id}`、`/{id}/logs`、`/return-orders`、`/{id}`、`/{id}/logs`；`GET /api/staff/drugs`、`POST /api/staff/drugs`（新增，初始库存 0）、`PUT /api/staff/drugs/{id}`（改价/启停，AP-01 已确认归药房管理员）；`GET /api/staff/stock-flows?drugId=&flowType=&keyword=&limit=`。全部 `@RequireRole(RoleCode.PHARMACIST)`，其他角色 403、未登录 401。
- **数据库约束**：`schema.sql` 药房表补 `chk_drug_price`、`chk_prescription_item_quantity/amount`、`chk_return_item_quantity`、`chk_stock_flow_type`（5 类白名单）、`chk_stock_flow_change`、`chk_stock_flow_balance`，`stock_flow` 增 `remark` 列与 `idx_stock_flow_occurred`；**已有数据库必须重新执行 `his/init-db.bat`**。
- **前端**：`pages/staff/PharmacyWorkbench.vue`、`api/pharmacy.ts`、路由 `/staff/pharmacy/workbench`（`meta.roles=['PHARMACIST']`）、`StaffLayout` 菜单、`auth.defaultStaffPath` 直达、`zh-CN.ts`/`en-US.ts` 新增药房与枚举/日志词条。

### 4.9 原虚构院区功能（已按需求移除）

- 历史迁移 `003_hospital_campus.sql` 曾新增教学虚构的“东软云医院（主院区/高新院区/城东院区）”及院区公告、`department.hospital_id`。
- 后续迁移 `005_remove_demo_hospitals.sql` 已删除 `hospital` / `hospital_announcement` 表与 `department.hospital_id`，并把原高新/城东模拟科室改名为“教学模拟内科/儿科/外科门诊”，不再显示任何虚构医院；“东软云医院”仅作为教学系统品牌名称保留。
- 高德地图配置：仓库已内置 `his-frontend/.env`（含浏览器端公开的 `VITE_AMAP_KEY`，已在 `.gitignore` 中放行并提交到 GitHub），克隆仓库后无论本地 `npm run dev` 还是服务器执行 `npm run build` 都会自动加载并内嵌该 Key，无需再手工创建 `.env.local`。如需更换 Key、启用了安全密钥或临时覆盖，可在 `his-frontend/.env.local` 或部署环境变量中设置 `VITE_AMAP_KEY` / `VITE_AMAP_SECURITY_CODE`（`.env.local` 仍被忽略、不提交仓库）。未配置 Key 或高德脚本加载失败时会降级为本地示意图；由于前端 Key 会随页面公开，建议在高德控制台为 Key 配置域名白名单（如服务器域名、localhost）。

### 4.10 成都真实医院参考（方案A试点，二甲及以上；历史，已由 006 替换为龙泉驿区口径）

- **数据与迁移**：`db/migrations/004_real_hospital_directory.sql`（增量，不重置现有数据）新增 `real_hospital` 与 `real_hospital_department`；首批 6 家真实医院（5 家三甲 + 1 家二甲：四川大学华西医院、四川省人民医院、成都市第三人民医院、成都市第二人民医院、成都市妇女儿童中心医院、四川省第五人民医院），共 205 个官方公开科室条目，其中 37 个科室有医院官网公开的楼栋/楼层/区域位置。`schema.sql`/`data.sql` 基线同步并写入迁移记录。
- **来源与边界**：只整理医院官网公开的科室列表及官方公开的楼栋/楼层/区域/诊室说明，逐条保存 `source_url` 和采集日期 `verified_at`（2026-12-29）；官网未公开固定诊室的科室 `locationPublished=false`，页面明确显示“官网未公开”，不编造房号。所有页面标注“不代表医院官方挂号信息，具体以现场指引/叫号屏为准”；教学模拟号源/排班仍为虚构数据，真实医院参考不参与挂号写库。
- **接口**：`GET /api/public/real-hospitals?lat=&lng=`（可选按直线距离排序）、`GET /api/public/real-hospitals/{id}`（医院信息 + 科室列表 + 位置字段），游客可访问，只读。
- **前端**：公众端 `/real-hospitals`（高德地图、定位最近、三甲/二甲筛选、免责声明）与 `/real-hospitals/:id`（医院信息、来源/采集日期、科室搜索与分类筛选、位置指引弹窗，字段对应院区/楼栋/楼层/区域/位置说明/建议路线/来源）；导航“真实医院”、首页真实医院入口可直接进入；`/hospitals` 与 `/hospitals/:id` 已重定向到真实医院参考路由。
- **验证**：Maven 89/89（含真实医院 5 项测试，原 5 项虚构院区测试随代码删除）；真实医院接口 27/27；Chrome E2E `node e2e/real-hospitals.mjs` 7/7；临时库验证 `schema.sql + data.sql` 全新建库成功。详见 `docs/成都真实医院参考数据说明.md`。

### 4.11 删除虚构院区，仅保留真实医院（迁移 005）

- `005_remove_demo_hospitals.sql` 删除虚构院区表与 `department.hospital_id`；原模拟科室/医生/排班/既有挂号与通知历史保留为“教学模拟挂号”（非真实医院），科室名称去掉“高新/城东”虚构分院区字样。
- 前端删除虚构院区选择/详情页与院区切换条；首页新增“成都真实医院参考已上线”入口与“本页预约挂号为教学模拟、不对应任何真实医院”提示；个人通知不再显示虚构院区字段；`/hospitals` 等旧地址自动重定向到 `/real-hospitals`。（004 的成都全市真实医院参考已在 006 中替换为龙泉驿区 6 家并接入模拟挂号，见 4.12）

### 4.12 医院范围锁定龙泉驿区（二乙及以上），预约挂号基于真实医院实现（迁移 006）

- **需求口径**：医院范围锁定 **成都市龙泉驿区**、等级 **二级乙等及以上**；预约挂号功能基于这些医院实现。004 的成都全市 6 家试点医院已整体替换。
- **数据与迁移**：`db/migrations/006_longquanyi_hospitals_booking.sql` 将真实医院参考替换为龙泉驿区 6 家（4 家三级甲等 + 1 家三级乙等 + 1 家三级综合医院：区一医院、区中医医院、区妇幼保健院、四川省第三人民医院、四川省人民医院东院（龙泉院区）、成都长江医院），共 **222 个官网公开科室**（`real_hospital_department`）；`010_hospital_floor_locations.sql` 依据 2026-12-30 补充采集的官网楼层索引图，为区一医院 31 个（《住院部电梯楼层索引》，说明中注明未细分门诊/病区）、区中医医院 33 个（《门急诊医技楼索引》《住院楼索引》）、省三医院 24 个（《门诊楼层分布索引》）科室补充官方位置，加上长江医院 28 个（官网《住院部大楼》楼层索引），共 **116 个官网公开位置**；其余 106 个科室统一 `location_published=0`“官网未公开”，不编造房号/诊室。区二医院（已与区中医医院一体化运行并停止原院区服务）、成都航天医院（已并入省三医院）不单列；仅“二级综合”未核实到二乙等次的机构暂不纳入，口径详见 `docs/成都真实医院参考数据说明.md`。
- **挂号与医院关联**：`department` 增加 `real_hospital_id`、`real_department_id`（外键关联真实医院/公开科室，`real_department_id` 唯一），为 142 个可预约临床/专科科室生成教学模拟挂号科室、142 个教学医生（`lq_doc_001..142` / `LQD001..142`，统一演示口令 `Doctor@2026`）与 14 天相对日期排班共 1988 条；旧教学临床科室及 91 条排班停用并保留历史挂号/通知/账号。医生、排班、号源仍为教学模拟虚构数据，不代表医院真实出诊。
- **后端**：`GET /api/public/departments?realHospitalId=`、`GET /api/public/schedules?realHospitalId=`、`GET /api/staff/schedules?realHospitalId=` 按医院过滤并带医院归属；`RealHospitalDepartmentVO.bookingDepartmentId` 标识可进入模拟挂号的科室；`ScheduleVO`、`RegistrationVO` 追加 `realHospitalId, realDepartmentId, realHospitalNameZh, realHospitalNameEn`，`RegistrationVO` 另追加 `location`（`RegistrationLocationVO`：医院名称/地址/电话/经纬度 + 官方科室名称 + `published` + 楼栋/楼层/区域/位置说明双语 + 官网来源与采集日期；历史未关联医院的挂号为 `null`）；模拟短信与就医指引按医院归属展示（有官网公开位置才展示位置参考）。新增 `TeachingScheduleAppService` / `TeachingScheduleJobs`：应用启动时及每小时为已关联真实医院的教学科室医生补齐“今天起 14 天内”缺失日期的排班（按 2026-12-29 起单双日交替上午/下午，每场 20 号，挂号费沿用医生最近排班；不覆盖已有排班/停诊/余号），避免相对日期种子过期后无号可约。
- **前端**：公众端首页 `/` = **“离你最近的医院”**：自动请求浏览器定位，按直线距离排序 6 家医院，高德地图（或降级示意图）用蓝点“我的位置”标出用户位置，展示最近医院横幅与 6 张医院卡片；点击最近医院按钮、医院卡片或地图标记才进入 `/booking/:hospitalId` 预约挂号页（`RegistrationExplorer` 按该医院公开科室展示教学模拟号源与预约，支持 `realDepartment` 预选科室）；登录后默认落到 `/` 附近医院首页，游客点预约跳登录并携带 `redirect=/booking/...` 回跳；旧链接 `/?hospital=ID` 自动跳 `/booking/ID`；`/real-hospitals` 列表/详情页的“预约挂号（教学模拟）”“预约该科室（模拟）”均进入 `/booking/:id`；`/my-registrations` 新增“预约医院（教学模拟）”列、“就诊位置”列与“查看位置”弹窗（已公开显示楼栋·楼层·区域摘要与位置详情/来源/导航，未公开提示官网未公开并给医院地址/电话/导航，历史挂号提示无医院位置）；全部文案保持“龙泉驿区 / 二乙及以上”和教学模拟边界说明。
- **验证**：Maven **102/102**（已合并远端 PR #8 的 ABC 报告审核/优待政策/审方/患者版小结；含此前 `ScheduleAppServiceTest` 3 项与本次 `TeachingScheduleAppServiceTest` 1 项）；Chrome E2E `node e2e/real-hospitals.mjs` **16/16**（含附近医院首页、地图“我的位置”标记、点击医院进入预约、登录后第一眼附近医院、区一医院楼层索引位置展示、完整预约→我的挂号“就诊位置”列/“查看位置”弹窗→未公开位置弹窗→就医指引→退号→短信）；`node e2e/registration-explorer.mjs` **8/8**；临时新库 `schema.sql + data.sql` 验证 6 家 / 222 科室 / **116 公开位置** / 142 可预约科室 / 1988 排班且旧临床科室与排班停用、迁移记录 001~010 齐全；本地库 `update-db.bat --no-pause` 依次应用 006~010 成功并保留历史挂号；启动后滚动排班任务自动补齐缺失日期。详见 `docs/成都真实医院参考数据说明.md`。

### 4.13 “我的挂号”查看已预约科室具体位置 + 官网楼层索引补充（迁移 010）

- **需求**：用户希望在“我的挂号”中直接查看已预约挂号科室的具体位置；同时把医院官网公开楼层索引图中明确列出的科室位置补充入库。
- **数据**：`db/migrations/010_hospital_floor_locations.sql` 更新 88 个科室位置（区一医院 31 个《住院部电梯楼层索引》、区中医医院 33 个《门急诊医技楼索引》+《住院楼索引》、省三医院 24 个《门诊楼层分布索引》），并将索引未列出的 16 个科室恢复为“官网未公开”说明；跨楼栋/多楼层与“住院部电梯楼层索引未细分门诊/病区”等口径全部写入 `location_note`，不编造房号/诊室；`data.sql` 同步为 222 科室 / 116 公开位置 / 001~010 迁移记录。
- **后端**：`RegistrationMapper.xml` 联表 `real_hospital` 与 `real_hospital_department`，`RegistrationVO.location` 随“我的挂号”列表/详情返回（含医院地址、电话、经纬度、科室位置、来源链接、采集日期）；`VisitGuideAppService` 就医指引保持原有逻辑。
- **前端**：`PortalMyRegistrations.vue` 新增“就诊位置”列（已公开：`楼栋 · 楼层` + `科室/区域`；未公开：`官网未公开固定位置`；历史挂号：`历史教学挂号（无医院位置）`）与“查看位置”弹窗：展示预约医院/科室、楼栋/楼层/区域、位置说明、位置来源链接、采集日期、医院地址/电话，提供“高德地图导航到院”与“查看医院公开信息”（`/real-hospitals/:id`）；未公开时给出明确提示与医院地址/电话/导航，不显示编造楼层。
- **验证**：E2E `node e2e/real-hospitals.mjs` 16/16（新增已公开位置的长江医院呼吸内科与未公开位置的妇幼保健院两条链路检查）；`node e2e/registration-explorer.mjs` 8/8；Maven 102/102；临时新库导入 `schema.sql + data.sql` 通过（6 家 / 222 官方科室 / 116 公开位置 / 142 可预约科室 / 142 医生 / 1988 排班）；本地已有库应用 010 成功并保留用户挂号记录。

### 4.14 高/中优先级缺陷修复（迁移 011）

- **P1-B 替诊候选修复**：迁移 `011_fix_replacement_and_review_flow.sql` 为龙泉驿区 142 位真实医院教学医生按医院建立等级梯队（每院 1 位主任医师、约 1/4 副主任医师、其余主治医师；首位/默认医生保持主治，确保默认与热门科室有更高等级候选）。`eligibleSchedules` 与 `createReplacement` 增加同医院约束：仅同医院、启用科室、启用医生、未来余号且等级严格更高的排班可作候选；跨院发起返回 400 `p1b.replacement.crossHospital`。`data.sql` 基线同步。
- **A2 审方流转修复**：`prescription_review` 新增 `doctor_response` 列与 `CANCELLED` 状态（`schema.sql`/迁移 011 同步）。医生重提处方时医生回应写入 `doctor_response`，不再占用/覆盖药师 `review_comment`；药师待审卡片显示医生回应，医生端把药师意见和“我的回应”分开显示；医生作废未缴费处方时同一事务把 PENDING 审方记录置为 `CANCELLED`，药师待审队列不再残留无法处理的僵尸记录，审方中心增加“已作废”筛选并展示关闭状态；迁移中同步修复历史 PENDING 回应与已作废处方的残留待审记录。
- **i18n 修复**：补充 `portal.reg.status`（中英）；修正药房目录两个 key 使用错误（改用已有 `pharmacy.catalogRequiredInvalid` / `pharmacy.catalogToggleTitle`）；`PortalAccount.vue`、`PortalBooking.vue`、`PortalMyRegistrations.vue`、`PortalReplacementOffers.vue` 中 P1-B 硬编码中文全部改为 vue-i18n 词条（中英各 1358+ 键、键集合一致）。
- **登录态与限流加固**：前端 `src/api/http.ts` 在响应 `status=401` 时同步清理 Pinia `useAuthStore()`，避免仅清 sessionStorage 导致界面仍显示已登录；`AuthSessionService` 令牌设置 24 小时过期并周期清理过期会话；`AiRateLimiter` 每 256 次请求或窗口到期清理过期客户端桶防止内存无界增长；`app.ai.trust-forwarded-for` / `allow-insecure-loopback` 支持 `APP_AI_TRUST_FORWARDED_FOR` / `APP_AI_ALLOW_INSECURE_LOOPBACK` 环境变量（反向代理部署时由可信代理覆盖 X-Forwarded-For 后开启）。
- **验证**：Maven **103/103**（新增 `AiRateLimiterTest.expiredClientBucketsAreCleanedUpToBoundMemory`）；前端 `npm run build` 通过；临时新库导入 `schema.sql + data.sql` 成功且 `schema_migration` 含 001~011；接口实测：同院替诊候选 98 条、跨院发起被 400 拒绝、接受后换到同院更高等级医生/排班且原价保留；未缴费处方作废后药房待审清单不再含该记录并进入 CANCELLED 列表；药师退回→医生重提 `doctorResponse` 独立保存、药师通过后 `reviewComment` 与 `doctorResponse` 均保留；本地已有库备份后应用 011 成功。

## 5. 测试与验收证据

> **口径说明（2026-12-29）**：下表保留P0/P1-A阶段及团队成员交付时的历史实测记录，不能把其中“67项/25张表/仅两种支付”等旧数字当作当前状态。**当前P1-B（含PR评审整改）**为33张表、Maven单测**71/71**、整改后前端构建**1823模块**；P1-B API32/32、替诊并发2/2、规则信誉UI9/9、挂号导航9/9、UX搜索解释5/5、收费模糊搜索7/7、目录7/7、深色字号5/5、P1全链16/16、主题4/4、支付3/3、药房7步、冒烟ALL PASSED；本轮全角色走查另实测药房流程7步、AI+检验流程通过。详见`../../11_搜索与滚动体验候选/README.md`、`../../12_搜索命中解释候选/README.md`及`../../05_范天辰_工作区/05_交付与验收/系统功能走查-20261229/走查报告.md`。RC1–RC5均为待验收候选，未重打旧zip。

| 测试 | 命令/位置 | 结果 |
|---|---|---|
| 后端单元测试（P0阶段历史67项） | `cd his && mvn clean test`（POM已统一Java17）；团队/李陈继54项 + 范天辰医生域13项（OutpatientAppServiceTest 5、PrescriptionAppServiceTest 4、PrescriptionLifecycleTest 4，新增支付方式可用性守卫测试） | **67/67通过，0失败0错误0跳过，14测试类**；历史P0基线实测；当前P1/RC后为71项见下行 |
| P1-A后端扩增单测 | 在P1分支 `mvn clean test` | **71/71通过，0失败0错误0跳过，15测试类**（原67项按P1三支付方式升级，新增MedicalCardDemoServiceTest3项、AI审校断言1项） |
| P1-A接口与跨域 | `python scripts/p1-api-smoke.py`；`python scripts/payment-gate-check.py` | **32/32通过**（倒计时字段、身份证/医保卡模拟读卡、失败无副作用、授权一次性、短信脱敏/隔离、退费三阶段/异常复核/模拟到账）；新支付口径 **9/9通过**；原api-smoke仍35/35 |
| P1-A真实Edge E2E | `node e2e/p1-flow.mjs`；`node e2e/payment-options.mjs`；`node e2e/theme-striped-table.mjs` | **16/16、3/3、4/4通过**：倒计时走秒、指引、草稿恢复/放弃/提交清理、医保卡失败拦截/成功支付、退费异常与复核、短信通知；深色斑马纹回归保持通过 |
| 团队范围接口冒烟（35 项） | 重置数据后 `python his/scripts/api-smoke.py`（脚本未改动） | **35 passed, 0 failed**（含改选保留原选定方式、未作废来源不可取消、已收费不可取消、医技退费边界、退药联动） |
| 李陈继范围接口冒烟（91 项） | 重置数据并重启后端后 `HIS_MYSQL=<mysql.exe> python his/scripts/tech-ai-smoke.py`（不设 `HIS_MYSQL` 时跳过医生开立/作废与直连数据库检查） | 91 passed, 0 failed（含 AI 限流第 11 次 429、无写库、草稿/开始/只读、跨科室隔离、收费/退费闸门、作废关闭收费单及取消留痕） |
| 并发抢最后 1 号 | 重置数据后 `python his/scripts/concurrency-test.py` | 50 并发成功 1、余号 1→0、1 张挂号单/1 个排队号；第二轮 0 成功；无 500 |
| 浏览器 E2E（团队范围） | 重置数据后后端+前端已启动，`cd his/his-frontend && npm run e2e`（脚本未改动） | 13 步全部 PASS（快捷登录/表单登录/退出、公众预约/取消/凭据/偏好、员工收费改选、医技退费告知、退药单联动退费、ROOT 管理页、员工退出） |
| 浏览器 E2E（李陈继范围） | 重置数据并重启后端后 `cd his/his-frontend && node e2e/lcj-flow.mjs` | **7 步全部 PASS**（首页定位已更新为 `[data-testid="registration-explorer"]`；覆盖 AI 游客问答/白名单跳转/仅内存会话，以及 lab01 草稿→开始执行→正式提交→已完成只读与操作留痕） |
| 截图 | `his/docs/screenshots/` | 原有 5 张 + `lcj-ai-zh-answer.png`、`lcj-tech-worklist-pending.png`、`lcj-tech-completed-readonly.png` |
| 药房域接口冒烟（96 项） | 重置数据并重启后端后 `HIS_MYSQL=<mysql.exe> python his/scripts/pharmacy-smoke.py` | 96 passed, 0 failed（含第 9 节 AP-01 药品目录维护 18 项）（权限/职责分离、种子、发药负向与成功、退药核收+收费员联动退费、入库与调整、10 并发入库、DB 约束与审计） |
| 药房域浏览器 E2E（8 步） | 重置数据并重启后端后 `cd his/his-frontend && node e2e/pharmacy-flow.mjs` | 8 步全部 PASS（含 AP-01 新增药品 D-AP01-E2E）（登录直达、发药扣库存、退药核收生成待退费退药单、入库 100→102、流水 60→59/59→60/100→102、390px 无横向溢出、无页面错误） |
| 药房截图 | `his/docs/screenshots/` | `zpf-pharmacy-dispense-pending.png`、`zpf-pharmacy-return-order.png`、`zpf-pharmacy-stock.png`、`zpf-pharmacy-flows.png`、`zpf-pharmacy-catalog.png`、`zpf-pharmacy-mobile.png` |
| 最终四人合并回归 | 范天辰新版整合复验：医生E2E6项；新版药房五阶段50并发250请求（`scripts/pharmacy-concurrency-v2.py`）14/14；医生→收费→新版药房真实跨域（`scripts/doctor-pharmacy-integration.py`）15/15；前端生产构建exit0（1789模块） | **全部通过**；完整日志在个人工作区`05_交付与验收/新版整合包复验-20261228/`。最终以范天辰 17:10 四方整合包为基线迁入 AP-01 增量并固定 Java 21 后全量回归：66 单测 / 96 冒烟 / 8 药房 E2E；官方`pharmacy-smoke.py`在隔离临时库副本78/78；原件硬编码共享库未直接运行 |

> 注意：接口冒烟、并发脚本、E2E 都会修改数据；每次运行前先执行 `his/init-db.bat` 重置种子数据（因 `tech_order` 增补留痕列，旧库必须重置）。`tech-ai-smoke.py` 与 `lcj-flow.mjs` 会消耗 AI 内存限流计数（默认 10 次/分钟），请在**重启后端后**运行，或等待 1 分钟窗口滑过。

## 6. 与其他成员的接口衔接

- **范天辰（门诊医生域）**：直接使用 `registration`（`WAIT_CONSULTATION` 接诊 → `IN_CONSULTATION` → `COMPLETED`）、`staff_account`/`department`/`schedule`；
  - 待收费单创建入口：开立医技申请/处方时写 `selected_payment_method`、`selected_by`、`selected_at`，保存来源单据与明细后，在**同一事务**调用 `SettlementAppService.createPendingSettlement(CreateSettlementCommand, OperatorType.STAFF, 操作人Id, 姓名)` 生成 `settlement(WAIT_PAY)` + `charge_item`（不要直接 INSERT `settlement`）；`sourceType` 分别传 `TECH_ORDER`/`PRESCRIPTION`，`items` 的分类、名称/单价/数量快照必须与来源明细一致，合计等于应收金额。
  - 处方号：`NoGenerator.nextPrescriptionNo()`（`RX` + 毫秒时间戳 + 3 位序号）。
  - 作废未缴费来源：`TechOrder.voidUnpaid(doctorId, now)` / `Prescription.voidUnpaid(doctorId, now)` 完成 `WAIT_PAY → VOIDED` 后，同事务调用 `SettlementAppService.cancelPendingByVoidedSource(sourceType, sourceId, reason, OperatorType.STAFF, doctorId, 姓名)`，待收费单随之 `CANCELLED`；已收费只能走退费。
  - 病历与归档：`BusinessObjectType.MEDICALRECORD` 用于病历保存/修改/归档的审计日志；`medical_record.archived_at` 已入表（`DATETIME NULL`，NULL=未归档），由门诊医生域在归档动作时写入。
  - `Registration.accept/complete` 已提供领域方法。患者/挂号/收费列表与权限校验可直接复用。
- **药品（Drug）读取归属**：`drug` 表归属药房药库域（张鹏飞）维护/写入库存；门诊医生域开处方时通过药房域提供的只读药品目录查询（启用的 `drug`）选择药品并固化 `drug_name_snapshot`/`spec_snapshot`/`unit_price_snapshot`；收费域（胡开鑫）**不读取 `drug` 表**，只使用 `charge_item` 快照；药房发药/退药时按 `Drug` 扣减/回补库存并写 `stock_flow`。
- **李陈继（医技域 + AI，已集成）**：医技开立已按上述约定调用 `SettlementAppService.createPendingSettlement`，作废调用 `TechOrder.voidUnpaid` + `SettlementAppService.cancelPendingByVoidedSource`；`startedAt/startedBy` 记录 BR-07 执行事实。稳定接口：`POST /api/staff/tech-orders`、`POST /api/staff/tech-orders/{id}/void`、`GET /api/staff/tech-orders?registrationId=`、`GET /api/staff/tech-items`（范天辰可复用 `TechOrderEditor.vue`）；公开 AI 接口 `POST /api/public/ai/qa` 与 `PortalAiAssistant.vue` 已挂载。详见 `docs/李陈继-医技域与AI助手交付说明.md`。
- **张鹏飞（药房药库域，已集成）**：发药 `POST /api/staff/pharmacy/prescriptions/{id}/dispense` 写 `DispenseRecord` 并扣减库存（`DISPENSE_OUT`）；退药核收 `POST /api/staff/pharmacy/prescriptions/{id}/return` 写 `ReturnOrder(WAIT_REFUND)`、`ReturnOrderItem`、`StockFlow(RETURN_IN)` 并回补 `drug.stock_quantity`；之后收费员调用 `POST /api/staff/return-orders/{returnOrderId}/refund`（`SettlementAppService.refundReturnOrder`）完成三单联动，核收与退费是两个事务。药库入库/调整为 `POST /api/staff/drugs/{id}/inbound`、`/adjust`。接口详见 `docs/公共接口清单.md` 第 10 节。
- 初始联调样例已在 `data.sql` 中提供（见第 3 节）。

## 7. 当前边界与未做项（如实说明）

- **P0冻结原口径（历史，仍保存在P0-R1标签/旧包）**：
  1. **P0时医保卡演示暂不开放**：当时前端只显示模拟现金/线上，后端拒绝`MEDICAL_INSURANCE_CARD_DEMO`；P1-A候选现已完成模拟读卡成功/失败与一次性授权后启用演示，见本节P1说明。
  2. **当前构建版本为Java21**：远端main/PR父POM `java.version=21`；正式构建使用JDK21。本机仅有JDK17时，评审整改用`-Djava.version=17`覆盖验证，并在验收记录如实标注，不把它当作JDK21实测。
  3. **边界正式纳入验收口径**：P0原未完成边界仍如实保留；P1-A候选只把模拟短信、模拟身份证/医保卡、AI逐条自审等增量纳入**候选待验收**范围，不代表P0历史结果被改写。真实设备/医保/资金、真实短信/在线模型、药品目录维护写端、长时混合压力/故障注入/多实例、完整六项矩阵仍未完成。
- **四人最终整合状态**：门诊医生工作台/接诊/病历/处方（FR-29/30，范天辰）已保留并适配新基线，不再进入占位页；药房药库域（张鹏飞新版正式实现）已迁入；胡开鑫公共底座/收费与李陈继医技/AI同包回归。医技申请与处方开立仍严格要求诊次处于 `IN_CONSULTATION`，种子挂号单为 `WAIT_CONSULTATION`，由医生登录接诊后即可演示。
- **本轮整合口径**：张鹏飞原新包只合并胡/李/张三人，不含范天辰医生域；范天辰已补合并并重跑。此最终基线由范天辰实施并自验，仍需张鹏飞/负责人确认；未做长时压力、故障注入与完整正式Vue多端主题/字号/英文矩阵。
- **张鹏飞范围内未做/边界**：AP-01 已确认归药房管理员，`POST/PUT /api/staff/drugs` 已落地（仅改目录不改库存与历史价格快照）；退药按 V1 口径整张处方退药；库存并发控制依赖数据库行锁 + CAS，未引入 Redis/MQ。
- **李陈继范围内未做/边界**：
  - FR-28 医技字典维护写界面（P1-B 教学候选，**已实现**）：ROOT 侧栏“医技项目维护”可新增/改名/改价/启停；`GET /api/staff/tech-items` 对普通医生/医技角色只读启用目录，`GET /api/staff/tech-items/admin/all`、`POST /api/staff/tech-items`、`PUT /api/staff/tech-items/{id}` 仅 ROOT 可用（普通医生/收费员写接口 403）；AP-02 正式权限口径仍待确认，不开放排班/挂号价格/医生资料维护。
  - AI 在线模型 `LLM_RAG` 默认关闭（`app.ai.llm-enabled` 默认 false，密钥/模型默认空），自动化仅以本地假 Provider / 本机 loopback 验证超时、非法输出与降级，未配置真实密钥或调用真实第三方模型。
  - AI 限流为单实例内存滑动窗口（默认 10 次/分钟/客户端，无 Redis/MQ），超限沿用本工程“HTTP 200 + `RestBean.status=429`”约定。
  - `tech-ai-smoke.py` 已优先调用真实门诊接诊接口（`POST /api/staff/outpatient/registrations/1/accept`）把种子挂号单由 `WAIT_CONSULTATION` 置为 `IN_CONSULTATION` 验证开立/作废；脚本结束仅通过数据库直连把种子挂号单恢复为 `WAIT_CONSULTATION`（缺少接诊接口的旧后端才回退数据库直连）；生产页面联调与范天辰接诊后状态一致。
- **P1-A加分项（教学候选，已自验）**：FR-13退号倒计时、FR-35身份证模拟读卡、FR-36医保卡演示、FR-37医生端草稿、FR-19模拟短信、FR-17退费进度/异常复核、FR-16模拟位置指引、FR-34知识库自审。仍为教学模拟，不接真实设备/医保/银行/运营商。
- **当前定版：P1-B阶段验收通过（2026-12-29，教学候选口径）**：新增33表中7张P1-B表。FR-15取号与签到独立事实/时间/渠道；FR-14按实际就诊人同日重复提示经确认后提交；FR-10爽约扣信誉、阈值限制公众线上、完成就诊恢复；FR-18非患者原因更高等级替诊，接受保留原挂号单和原价并换真实医生排班，拒绝转人工跟进；FR-28仅ROOT可维护医技项目目录。规则默认值来自`p1b_policy`且明确标注待业务确认，不是正式院规；替诊并发接受已行锁加固。
- **权限更新**：AP-01已确认药品目录归药房管理员，远端main的`POST/PUT /api/staff/drugs`及药房目录维护界面予以保留；本次P1-B只新增ROOT医技项目目录，不覆盖AP-01、不开放排班/价格/医生资料维护（AP-02仍待确认）。
- **FR-33已实现**：发药、退药核收、入库/盘盈盘亏与库存流水均可真实操作；不属于未做项。
- **P2不属P1**：FR-22～25等本期不排开发，只保留设计文档。
- **排班/价格维护界面**：P1-C 教学候选已由 ROOT 在“排班运营”（`/staff/admin/schedules`）维护开诊/调号/停诊复诊（审计+唯一键+增量迁移002）；药品/挂号价格、医生资料维护仍不开放，AP-02 正式口径待确认。

## 8. 文档索引

- [公共接口清单](./docs/公共接口清单.md)
- [P1-A加分项实现与验收说明（候选）](./docs/P1-A加分项实现与验收说明.md)
- [挂号导航优化说明（P1后优先级第一的增量候选）](./docs/挂号导航优化说明.md)
- [挂号导航科室目录扩充说明（RC3：四级目录/模拟医生）](./docs/挂号导航科室目录扩充说明.md)
- [挂号导航搜索与滚动体验说明（RC4阶段）](./docs/挂号导航搜索与滚动体验说明.md)
- [挂号导航搜索解释说明（RC5现行）](./docs/挂号导航搜索解释说明.md)
- [胡开鑫职责交付与验收记录](./docs/胡开鑫-职责交付与验收记录.md)
- [AI 公开接入预留说明](./docs/AI公开接入预留说明.md)（已按本工程实际集成结果更新）
- [李陈继-医技域与AI助手交付说明](./docs/李陈继-医技域与AI助手交付说明.md)
- [张鹏飞-药房药库域正式工程交付说明](./docs/张鹏飞-药房药库域正式工程交付说明.md)
- 项目根目录原始需求文档：`../需求优先级与开发路线图.md`、`../需求规格说明书.md`、`../角色权限矩阵.md` 等。
