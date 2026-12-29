# PR #2评审整改（2026-12-29）

> 来源：李陈继、胡开鑫对GitHub PR #2的逐项反馈。本文件记录处理结果；修复保留在`P1B-RC2-20261229`之后的新提交，不移动任何旧标签。

## 一、已修复的功能/一致性问题

1. **定时爽约结算事务代理失效（李陈继问题3）**
   - 删除`P1bAppService`内`@Scheduled`自调用；新增独立Spring Bean`P1bScheduledJobs`，其定时入口调用注入的`P1bAppService.settleDueNoShows()`，确保经过代理、开启`@Transactional`。
   - 真实故障注入验证：对`no_show_record`增加仅用于验证的INSERT SIGNAL触发器，令定时任务在`UPDATE patient_credit`后失败；等待真实定时器触发后信用分仍100、no_show 0、流水0（三表完整回滚）。`performance_schema`确认定时执行了credit UPDATE及失败INSERT。删除触发器重启后定时任务正常结算：score 100→80、no_show=1、ledger=1。
2. **替诊“接受”缺状态守卫（胡开鑫问题2）**
   - 接受前锁定挂号单并核对仍为`RESERVED/WAIT_CONSULTATION/WAIT_PAY`且原预约日期未过；不满足时把待告知单置为`INVALIDATED`、人工跟进关闭、写原因，不扣替诊排班号源、不改原挂号；审计`INVALIDATE_STALE`。
   - 实测：告知期间退号（CANCELLED）、医生接诊并完成（COMPLETED）、原预约日期已过三条路径接受均返回INVALIDATED且目标余号不变；原挂号状态/原排班不变；无效告知再次响应返回400。
   - schema `chk_replacement_status`新增`INVALIDATED`；前端公众/收费员展示中文失效说明。
3. **公开退费异常报告并发重复（胡开鑫问题4）**
   - `reportPublicException`先对`settlement`行`SELECT ... FOR UPDATE`再查OPEN并插入，避免两个并发请求都读到无异常。实测同一退款单并发两次公开报告恰1次200、1次409，DB仅1条OPEN。
4. **医保卡演示令牌在来源校验前被消费（胡开鑫问题5）**
   - `SettlementAppService.pay`把`medicalCardDemoService.consume`移动到来源状态/金额/选定支付方式校验通过之后、settlement落账之前。实测先人为令来源VOIDED，第一次付医保卡返回400且不消费；恢复来源WAIT_PAY后用同一授权令牌一次成功。失败时事务仍回滚来源状态。
5. **ROOT角色菜单漏两项（胡开鑫问题1）**
   - `AdminRoles.vue#MENU_CODES`补`admin.tech-items`、`cashier.replacements`；真实Edge中ROOT“角色与菜单”可见并可勾选两项。
   - **语义澄清**：当前菜单码只决定前端侧边栏可见路由，不承担接口授权。后端每个业务接口由`@RequireRole`独立鉴权，授予/移除菜单都不会扩大或缩小接口权限；本阶段不声称菜单管理能授权/收回功能。若需菜单即权限，应另立权限模型改造，不属于本次修补。
6. **冷启动偶发把未加载显示成“无号”（李陈继问题2）**
   - `PortalHome`初始`loading=true`，onMounted将政策/信誉/科室/专科目录/排班改为并行启动；`RegistrationExplorer`加载期不渲染搜索/目录/日期条，只显示“正在读取真实号源…”，数据返回后才显示真实有号/无号。
   - 真实Edge强制延迟`/api/public/schedules` 2.2秒：加载期DOM无日期条与日期卡；返回后首日显示“上午 余20”。原`registration-explorer.mjs`9/9通过。
7. **替诊页显示后端枚举码（李陈继问题3）**
   - 新增`utils/p1bLabels.ts`映射医生等级、替诊选择状态、人工跟进状态；公众/收费员页面替换直接渲染。实测显示“李医生·主治医师 / 陈医生·副主任医师 / 待患者选择 / 无需人工跟进”，页面无ATTENDING/ASSOCIATE_CHIEF/PENDING_PATIENT/NONE等原码。
8. **p1-api-smoke.py与新规则不一致（李陈继问题）**
   - `scripts/p1-api-smoke.py`第74行起的首次预约请求补`"confirmDuplicate": True`，附因种子王建国当日已有有效挂号的注释；其余断言/逻辑不动。真实运行仓库原脚本**32/32**通过，README“32/32”恢复一致。

## 二、文档口径

- 官方GitHub `main`/集成分支`pom.xml`的`java.version=21`；README不再写父POM JDK17。本机无JDK21时使用命令行显式`-Djava.version=17`做的临时验证会如实标注为覆盖测试，不等同于正式构建JDK21。
- 当前架构33张表（含P1-B新增7张），README不再用26/25张表描述当前。P0/P1历史段落中的旧数字保留但标明历史。
- 菜单码与接口授权分离，不以“角色与菜单”充当权限授权/回收。

## 三、验证记录

- 仓库真实运行`p1-api-smoke.py`：32/32。新增审查专项真实HTTP6组全通过（三种失效告知、并发退费异常、医保令牌顺序）；原P1-B API32、替诊并发2、规则信誉UI9、registration-explorer9通过。
- 形成整改证据于`05_范天辰_工作区/05_交付与验收/PR评审整改-20261229/证据/`，最终同步GitHub PR #2。

## 四、仍然保留的边界/待办（非本次功能缺陷）

- 原始P1-B专项脚本仍是本地验收证据，尚未全部整理为仓库可移植脚本。PR验收说明已明确；这是后续自动化套件归档工作，不把本地日志当成仓库可复跑脚本。
- `init-db.bat`定位mysql与pause是原main基线脚本问题，本次不改变；评审/CI需使用等价schema/data导入或已有环境变量。后续可单独把脚本改为可靠定位/非交互。
- 规则数值仍是教学候选默认，未经业务正式确认。

## 五、组员复核补充加固（2026-12-29）

在原整改基础上补充以下加固，保持上述口径不变：

1. **替诊“过期”覆盖替诊日**：接受替诊前同时校验原预约日与替诊日；任一日早于当天（MySQL `CURDATE()` 口径）或原挂号已退号/接诊中/完成时，告知单置为 `INVALIDATED` 并返回最新状态，不占替诊排班号源、不改挂号单（审计 `INVALIDATE_STALE`）。公众端失效卡片同步显示。
2. **退费异常 OPEN 唯一性数据库兜底**：`refund_exception` 新增 `open_settlement_id` 生成列与唯一索引 `uk_refund_exception_open`，并发插入冲突转为 409 `refund.exception.alreadyOpen`；`simulateArrival` 与公开异常报告共用收费单行锁。
3. **医保演示令牌回滚恢复**：`MedicalCardDemoService.consume` 通过 Spring `TransactionSynchronization` 在事务回滚时恢复授权（事务进行中仍不可被并发复用，提交后才永久失效）；即使失败发生在落账/凭据等后续步骤，同一令牌在120秒有效期内仍可复用。新增2个单测覆盖回滚复用与提交后失效（Maven 73/73）。
4. **ROOT“角色与菜单”页口径提示**：页面顶部新增提示条（`data-testid="role-menu-scope-notice"`）与中英文词条，明确“菜单编码只控制侧边栏显示，接口授权由后端按角色（RequireRole 注解）校验，菜单不等于接口授权”；`docs/公共接口清单.md` §7 同步白名单与口径。
