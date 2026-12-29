# P1-A加分项实现与验收说明（2026-12-28候选）

> 基线：分支`p1a/20261228`，从热修提交`1a8df0da097ea2ac7514f7d7df95fd803b5b7f5a`（父提交为冻结标签`P0-R1-20261228`）继续。  
> 状态：**P1-A课程实训候选版本，范天辰自验；尚未经团队/负责人正式签收，不等于生产系统或第三方审计。**  
> 旧`P0-R1-20261228`标签不改写；原两个P0 zip已隔离标记未含热修，最终待重打包。本候选已含深色斑马纹热修。

## 1. 交付范围与实际落位

| P1-A项 | 实际实现 | 主动边界 |
|---|---|---|
| FR-13 退号规则与截止提示 | `RegistrationVO`新增服务端`cancelRemainingSeconds`/`cancelRuleCode`；`CancelDeadlineNotice.vue`在预约成功弹窗、我的挂号表格和退号确认弹窗显示可退状态/截止时间；当日窗口 `mm:ss` 实时走秒，到期禁用并重新拉取；退号仍复用原服务端`canCancel`/`cancel` | 不改号源释放规则，不新增第二套截止算法；最终由服务端校验 |
| FR-35 身份证模拟读卡 | 收费员建档弹窗按钮→`POST /api/staff/demo/id-card/read`→固定虚构林晓岚预置填表；醒目标“固定教学数据/未连接真实读卡器”；仍需人工核对保存 | 不接真实设备，不自动建档，不是真实身份核验 |
| FR-36 医保卡模拟支付 | `PaymentMethod`开放第三演示方式；医生医技/处方界面可见并只选择；收费员弹窗可选并挂载`MedicalCardDemoReader.vue`，可分别模拟读卡成功/失败；后端成功才发120秒、绑定收费员、一次性随机令牌；`SettlementAppService.pay`在来源状态/金额/选定方式校验通过后、落账前校验令牌，缺失/过期/已用/他人令牌拒绝且无副作用；令牌在收费事务提交后才算最终消费，事务回滚（收费失败）时自动恢复、有效期内可复用；到院现场缴费共用同一校验；凭据/日志区分所选/实际方式 | 仅内存令牌+固定演示卡号；不接真实医保/结算/读卡器；失败可重试，不做真实医保支付失败冲正 |
| FR-37 本地表单草稿 | 通用`useFormDraft.ts`+`FormDraftBanner.vue`；键=`his.form-draft.v1:命名空间:staff:<staffId>:<业务作用域>`；450ms防抖本地保存，只传白名单字段且剔除凭据/证件/卡号类键；刷新/重开显示发现草稿与保存时间，用户明确“恢复”或“放弃”；正式提交/主动重置清理；已接病历、医技申请、处方编辑 | 纯浏览器localStorage，不写业务库、不改变状态；公众预约/建档表单尚未接入（尤其不将证件号/手机号落草稿）；不跨设备同步 |
| FR-19 模拟短信通知 | 新表`sms_notification`+`SimulatedNotificationService`；成功预约/挂号→`REGISTRATION_SUCCESS`，线上预约→`CANCEL_WINDOW`，退号→`REGISTRATION_CANCELLED`，退费受理→`REFUND_ACCEPTED`，模拟到账→`REFUND_ARRIVED`；全站只存脱敏手机号与`DEMO_SMS_GATEWAY`；公众“短信通知”页按账号查看、可刷新 | 不发真实短信、不发验证码、无运营商送达/计费；未登记手机号记`SKIPPED_NO_PHONE`；失败业务不产生成功通知 |
| FR-17/NFR-07 退费进度与异常复核 | 新表`refund_exception`与`settlement.simulated_arrival_at`；公众“费用与凭据”已退费单可看`RefundProgressVO`：模拟轨迹、受理时间、预计最迟24h时间、剩余秒数、状态；模拟处理中可提交异常；收费员“退费办理”页展示已退费进度、异常复核队列，可标记模拟到账或确认办结/维持处理中；复核必须写说明；状态`PROCESSING_SIMULATED/EXCEPTION_REVIEW/ARRIVED_SIMULATED`，始终`actualFundsMoved=false` | 无银行/第三方渠道、无真实退款/到账凭证、无自动打款；提前模拟到账仅用于演示；“维持处理中”不产生真实追款/投诉工单；不把药房待退费当成已受理退款 |
| FR-16 模拟位置指引 | `VisitGuideAppService`+公众我的挂号“查看指引”；业务节点来自本人真实挂号（科室、医生、日期时段、状态），院区/楼栋/楼层/区域/房间为固定教学映射（如全科门诊→门诊楼1层A区101诊室），中英文路线；未知科室`locationAvailable=false`并提示到综合服务台；他人挂号403 | 无地图、实时定位、院内导航或实时排队；不保证楼层临时调整；不是医疗急救指引 |
| FR-34 AI内容/双语/交互审校 | `knowledge-base.json`升至`1.1.0`，19条原有逐条自审并新增`notifications.simulated`共20条；修订支付、退号倒计时、到院实际流程、退费进度/异常复核、位置指引、适老说明，纠正旧原型“到院取号+签到”“排班卡显示诊室”“无缝自动换字号”等不实说法；新增`NOTIFICATIONS`白名单键/按钮；原安全拒答、限流、离线降级保留 | 教学自审不是临床/第三方审校；LLM在线仍关闭未配置真实模型；不读取个人业务数据、不代办；审校台账在个人工作区P1证据目录 |

## 2. 数据库与兼容性

- 当前`his_cloud`基线由23表增至**25表**：新增`sms_notification`、`refund_exception`；`settlement`新增可空`simulated_arrival_at`。`schema.sql/data.sql`仍是课程重置式基线，**旧库必须用官方`init-db.bat`重建，无生产在线迁移承诺**。
- 新通知/进度表不参与资金或核心状态机；核心退费仍以原收费单`REFUNDED`为准。`actualFundsMoved`字段永远`false`，短信记录只证明“系统模拟生成记录”。
- 原P0现金/线上收费、收费/退费/退药/作废联动未改；P1开放医保演示后，P0“拒绝医保卡”的旧断言/测试已按新口径升级，原P0证据仍保留在旧包中。

## 3. 接口与页面

- 新增/变更接口详见`docs/公共接口清单.md`第11节；新增错误消息均在`MessageService`提供中英文。
- 新页面/组件：`CancelDeadlineNotice.vue`、`MedicalCardDemoReader.vue`、`FormDraftBanner.vue`、`StaffRefundFollowup.vue`、`PortalNotifications.vue`；新增路由`/notifications`和公众导航“短信通知”。
- 界面仅用现有主题token和双语key，中英文locale新增成对101条键；深色stripe修复保留并由主题回归持续验证。

## 4. 自验结果（详见个人工作区P1证据）

| 验证 | 结果 |
|---|---:|
| Maven单测（POM默认JDK17，clean test） | **71/71通过，0失败/错误/跳过，15测试类**；原67项按P1支付三方式升级，新增MedicalCardDemoServiceTest3项与AI审校断言1项 |
| 前端生产构建 | exit0，1807模块，约5.8秒（具体以最终构建日志为准） |
| `scripts/p1-api-smoke.py` | **32/32通过**：授权/无副作用/重放、倒计时字段、位置权限、短信脱敏与账号隔离、退费进度/异常/复核/到账 |
| `scripts/payment-gate-check.py`（P1更新） | **9/9通过** |
| `scripts/api-smoke.py`旧回归 | 35/35通过 |
| `scripts/pharmacy-smoke.py`旧回归 | 78/78通过 |
| `scripts/doctor-pharmacy-integration.py`旧回归 | 15/15通过 |
| `scripts/tech-ai-smoke.py`旧回归 | 需重启清空AI内存限流后运行，最终通过数见最终自验证据 |
| `e2e/p1-flow.mjs`真实Edge | **16/16通过**，含倒计时实走秒、位置弹窗、生成3类短信、病历草稿自动保存/恢复/放弃/提交清理、医技/处方草稿恢复、身份证模拟读卡填表、医保卡失败拦截与成功支付、退费→异常→复核→到账公众/员工UI |
| `e2e/payment-options.mjs`（P1更新） | **3/3通过**：医生医技/处方、收费端三方式及医保读卡控件 |
| `e2e/theme-striped-table.mjs` | **4/4通过**：热修在P1候选仍有效 |

## 5. 仍未完成/不得夸大

1. 这是一轮AI实施并自验的P1-A候选；仍需负责人/团队验收、现场人工复测、最终正式签收与发布归档。
2. P1-B未确认规则（爽约信誉扣分/恢复、相近时段冲突阈值、替诊审批/SLA、取号签到次序P-14、其他未确认P/AP项）没有硬编码；仍不排开发。本候选只纠正AI/界面旧原型承诺，使其与已上线P1-A一致。
3. FR-37的公众预约/建档表单未接入本地草稿；医保/身份证仅固定模拟预置；短信仅站内模拟；退款进度仅站内模拟；位置仅固定映射；AI仅离线20条；真实模型/外部通知/设备/资金、长时混合压力、多实例、故障注入、完整六端矩阵均未验证。
4. 性能/并发只沿用P0已有50并发/250请求回归，未新增长时P1混合压测；新授权是单实例内存表，不用于多实例生产。

## 6. 复现命令

```powershell
cd E:\26Java实训\his1\his
cmd /c "init-db.bat --no-pause"
mvn clean test
mvn -DskipTests package
python scripts\p1-api-smoke.py       # 每轮前重置
python scripts\payment-gate-check.py # 每轮前重置
cmd /c "init-db.bat --no-pause"
cd his-frontend
$env:CHROME_PATH='C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'
node e2e\p1-flow.mjs                 # 种子态运行，会改测试库，结束再重置
node e2e\payment-options.mjs
node e2e\theme-striped-table.mjs
```
