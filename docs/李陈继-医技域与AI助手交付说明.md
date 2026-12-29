# 李陈继交付说明——医技域（FR-30/31）与 P1 受控 AI 就医问答助手（FR-34）

> 交付位置：`his` 正式工程（`com.neusoft.his` 包名，沿用既有 `RestBean` 四字段、失败 HTTP 200 + `status`、`BusinessException` + `MessageService`、`@RequireRole`/`AuthContext`、MyBatis XML 与 `business_log`）。
> **2026-12-28 同步更新**：团队更新了 `his`（新增 `SettlementAppService.createPendingSettlement` 统一待收费单创建入口、`Settlement.cancel`/`cancelPendingByVoidedSource` 来源作废自动关闭待收费单、`SettlementVO.cancelReason/cancelledAt`、`SettlementStatus.CANCELLED`、`BusinessObjectType.MEDICALRECORD`、`medical_record.archived_at`、处方作废/处方号等）。本交付已基于更新后的 `his` 重新合入：保留团队全部更新，医技开立/作废改为调用收费域新接口，未覆盖团队文件；本说明、README、接口清单与测试脚本已同步更新。
> 合并来源：独立切片 `cloud-hospital-tech-ai` 中李陈继负责的设计、知识库、测试与前端组件，均已按正式工程约定适配；未引入 `/api/demo/**` 演示认证/收费替身或独立 Maven 模块。

## 1. 交付范围

| 模块 | 交付内容 |
|---|---|
| 医技字典（FR-01/05/30/31/28） | `TechItem` 校验（编码 `CHECK-/LAB-/TREAT-` 格式、类型、双语名、非负两位小数价格、控制字符）；启动时 `StartupCatalogValidator` 校验 6 条种子（含停用项）；`GET /api/staff/tech-items` 对普通医生/医技角色只读启用目录（支持 `techType`/`keyword`）；**FR-28 维护写界面已在 P1-B 教学候选实现：ROOT 侧栏“医技项目维护”及 `GET /api/staff/tech-items/admin/all`、`POST /api/staff/tech-items`、`PUT /api/staff/tech-items/{id}` 仅 ROOT 可用；AP-02 正式口径仍待确认** |
| 医技申请（FR-30/31） | `TechOrder`/`TechOrderItem` 领域、`CheckOrderHandler`/`LabOrderHandler`/`TreatmentOrderHandler` 三类结果模板策略、`TechOrderAppService`、`TechOrderController`；开立/作废未缴费/开始执行/保存草稿/正式提交/工作台/医生查询/详情/留痕/退费资格全部接口 |
| 收费退费联动（FR-05/08/12、BR-07/18） | 开立时在同一事务调用更新后的 `SettlementAppService.createPendingSettlement(CreateSettlementCommand, ...)` 生成待收费单+收费明细；作废时先 `TechOrder.voidUnpaid(doctorId, now)`（仅开立医生、仅 `WAIT_PAY`），再调用 `SettlementAppService.cancelPendingByVoidedSource(...)` 将待收费单置为 `CANCELLED`（写 `cancelReason/cancelledAt`）；收费成功由 `SettlementAppService.pay` 调 `TechOrder.markPaid()` 进入 `WAIT_EXECUTE`；退费由 `SettlementAppService.refund` 校验告知确认后调 `TechOrder.markRefunded(operatorId, reason, now)`，仅 `WAIT_EXECUTE && startedAt == null` 可退，退费清空草稿并写 `refundedAt/refundedBy/refundReason` |
| 团队更新兼容 | 复用团队已有的 `SettlementStatus.CANCELLED`、`Settlement.cancel(reason, operatorId, now)`、`SettlementVO.cancelReason/cancelledAt`；前端收费办理沿用团队已加的 `CANCELLED` 筛选/展示/取消原因，仅补充医保卡（演示）支付方式选项；未改动团队 `api-smoke.py` 的 35 项断言与 `e2e/smoke.mjs` 的 13 步流程 |
| P1 AI 助手（FR-34） | `com.neusoft.his.ai.**`（`AiQaAppService`、`AiKnowledgeBase`、`AiPrivacyMasker`、`AiRateLimiter`、可选 `OpenAiCompatibleAnswerProvider`、`AiProperties`/`AiConfiguration`）；`POST /api/public/ai/qa`（游客可调用，不加 `@RequirePublic`）；19 条审定知识库 `resources/ai/knowledge-base.json`；`app.ai.*` 配置 |
| 前端 | `pages/staff/TechWorklist.vue`、`components/TechResultForm.vue`、`components/BusinessLogTimeline.vue`（接入 `tech.workbench` 菜单与路由）；`components/TechOrderEditor.vue`（供范天辰医生工作台复用，未单独路由）；`components/PortalAiAssistant.vue`（仅挂载 `PortalLayout.vue` `<main>` 后）；`api/public/ai.ts`、`api/tech.ts`、`utils/techResult.ts`、`utils/format.ts`；`styles/tech-ai.css`；`locales/zh-CN.ts`、`en-US.ts` 补齐 `ai.*`/`tech.*`/`doctor.*`/枚举/日志词条（共 557 键，与更新后基线 387 键无冲突） |
| 测试与证据 | 后端 54 项单元测试（原 14 + 本次新增 40）；`scripts/tech-ai-smoke.py`（91 项接口冒烟）；`his-frontend/e2e/lcj-flow.mjs`（7 步浏览器 E2E）；3 张新增截图；更新后 `scripts/api-smoke.py` 实测 35 项全部通过；`e2e/smoke.mjs` 13 步全部通过 |

## 2. 关键设计约定

1. **BR-07 实际开始执行事实**：不新增状态，使用 `startedAt/startedBy` 表达“已开始执行但结果未出/未提交”。`startExecution` 是唯一写入入口；草稿不写 `startedAt`；`complete` 要求 `startedAt != null`；退费资格只依据状态与 `startedAt`，与是否保存草稿、是否正式提交无关。
2. **草稿/正式结果隔离**：`resultContentDraft` 仅本科室本类型医技角色可见；医生接口（列表/详情）服务端强制清空草稿及草稿时间/保存人；正式 `resultContent` 仅 `COMPLETED` 后对医生可见；完成/退费清空草稿；完成后任何开始/草稿/提交均 409。
3. **科室/类型/开单归属隔离**：医技角色只能访问 `techType == 角色类型` 且 `executingDepartmentId == 本人科室` 的申请（worklist 查询条件 + 单条详情/操作双重校验）；医生只能查询/开立/作废本人接诊（`registration.doctor_id == 本人`）且 `IN_CONSULTATION` 的挂号单；ROOT 只读留痕、不能查看业务详情或操作；收费员/药房不能访问医技工作台/详情（退费资格仅收费员可读）。
4. **结果模板校验**：纯文本 `字段名：内容`（每行一字段），≤2000 字符、字段≤1000、禁止 HTML、未知/重复/无标签行拒绝；`CHECK` 两项必填；`LAB` 必填「检验结果」且须含数字或阴性/阳性/正常/异常/negative/positive/normal/abnormal 等结果词，「检验备注」选填；`TREATMENT` 两项必填。前端 `RESULT_FIELDS` 与后端 Handler 标签严格一致。
5. **并发与事务（复用收费域新约定）**：开立多张申请先全量校验再落库，同事务插入申请/明细后调用 `SettlementAppService.createPendingSettlement`（唯一待收费单入口，按 `(sourceType, sourceId)` 幂等，同时写收费明细与 `SETTLEMENT CREATE` 日志），再写 `CREATE_TECH_ORDER` 日志；作废在行锁内完成 `WAIT_PAY → VOIDED` 后调用 `cancelPendingByVoidedSource` 关闭待收费单（写 `SETTLEMENT CANCEL` 日志）并写 `VOID_UNPAID` 日志；任一失败整笔回滚。状态更新使用 `WHERE status/started_at` 条件更新，影响行数非 1 抛 409 `tech.order.state_changed`；写操作使用 `SELECT ... FOR UPDATE` 锁行。
6. **收费与退费金额**：开立按目录单价×数量快照，合计写入 `totalAmount` 并传给 `CreateSettlementCommand.receivableAmount`；`createPendingSettlement` 校验来源状态、金额与挂号单归属。收费/退费金额与来源校验由 `SettlementAppService` 负责，医技域不重复收费逻辑；收费改选保留医生原选定方式（由收费域实现）。
7. **审计日志**：`CREATE_TECH_ORDER`、`VOID_UNPAID`、`START_EXECUTION`、`SAVE_RESULT_DRAFT`、`COMPLETE_TECH_ORDER` 写入 `business_log`（`BusinessObjectType.TECH_ORDER`）；收费/退费沿用 `SettlementAppService` 的 `PAY`/`REFUND_NOTICE_CONFIRMED`/`REFUND`；新建/取消待收费单写 `SETTLEMENT CREATE/CANCEL`；只记长度/状态/金额/原因/备注，不记草稿或结果正文。
8. **AI 安全边界**：限流（默认每客户端每分钟 10 次，超限 `RestBean.status=429`，HTTP 仍 200）→ 输入校验（空/超 300 字 `status=400`）→ 安全拒答（紧急/提示注入/隐私索要/业务代办/涉医专业问题，固定拒答且不检索/不调用模型）→ 关键词检索 TopK≤3 → 可选 `LLM_RAG`（脱敏后调用、总超时、结构化输出/引用子集/语言/HTML/URL 校验，任一失败降级）→ `KNOWLEDGE_BASE` 保底。AI 不注入业务 AppService/Mapper，不读写业务表，不写 `business_log`，不保存原文。
9. **AI 前端**：`PortalAiAssistant.vue` 仅在公众端 `PortalLayout.vue` 挂载；白名单映射 `SCHEDULE_SEARCH→/`、`MY_REGISTRATIONS→/my-registrations`、`PREFERENCES→/preferences`；游客点击需登录页面时由既有路由守卫带去登录并保留 `redirect`；关闭或离开页面即清空会话，不写 `localStorage`/`sessionStorage`/Pinia 会话；不使用 `v-html`，全部文本插值。

## 3. 本次在更新后工程上的合并/修改清单

### 后端（`his-common` / `his-server`）
- 新增（李陈继）：
  - 领域：`domain/TechItem.java`、`domain/TechOrderItem.java`。
  - 策略：`handler/{TechOrderHandler,AbstractTechOrderHandler,CheckOrderHandler,LabOrderHandler,TreatmentOrderHandler}.java`。
  - DTO/VO：`dto/{CreateTechOrdersCommand,CompleteTechOrderCommand,SaveTechResultDraftCommand,VoidTechOrderCommand}.java`；`vo/{TechOrderVO,TechItemVO,TechOrderItemVO,TechRefundEligibilityVO}.java`。
  - Mapper/XML：`mapper/{TechItemMapper,TechOrderItemMapper}.java` + XML；`mapper/TechOrderMapper.java` + `resources/mapper/TechOrderMapper.xml`（扩展查询与条件更新；`update` 同步新列，保留收费侧调用）。
  - 应用服务：`app/TechOrderAppService.java`（注入并调用 `SettlementAppService.createPendingSettlement/cancelPendingByVoidedSource`）、`app/TechItemAppService.java`。
  - 控制器/配置：`controller/{TechOrderController,TechItemController,PublicAiQaController}.java`；`config/StartupCatalogValidator.java`；`support/NoGenerator.java`（新增 `nextTechOrderNo()`，保留更新后的 `nextPrescriptionNo()`）；`support/MessageService.java`（仅追加 `tech.*`/`ai.*` 词条，保留更新后 `settlement.create.*`/`cancel.*`/`techOrder.void.*`/`prescription.void.*` 等）。
  - AI：`ai/config/{AiProperties,AiConfiguration}.java`、`ai/knowledge/AiKnowledgeBase.java`、`ai/model/*`（10 个）、`ai/privacy/AiPrivacyMasker.java`、`ai/provider/{AiAnswerProvider,AiProviderException,OpenAiCompatibleAnswerProvider}.java`、`ai/ratelimit/AiRateLimiter.java`、`ai/service/AiQaAppService.java`；`resources/ai/knowledge-base.json`。
  - 测试：`domain/{TechItemTest,TechOrderDomainTest}.java`、`handler/TechOrderHandlersTest.java`、`ai/{knowledge,privacy,ratelimit,provider,service}/*Test.java`（新增 40 项；其中 `TechOrderDomainTest` 的作废/取消用例已对齐更新后的 `TechOrder.voidUnpaid`/`Settlement.cancel` 语义）。
- 合并修改（保留团队更新）：
  - `domain/TechOrder.java`：在更新后的基线上合并 `voidedAt/voidedBy/refundedAt/refundedBy/refundReason/draftSavedAt/draftSavedBy` 与 `markPaid(now)/startExecution/saveResultDraft/complete/markRefunded(operatorId,reason,now)`；保留更新后的 `voidUnpaid(doctorId, now)` 本人校验与 `techOrder.void.notPrescribingDoctor/techOrder.void.invalidStatus` 语义，并补写 `voidedAt/voidedBy`。
  - `app/SettlementAppService.java`：仅将医技退费行改为 `order.markRefunded(operator.getId(), reason, now)`，使 `refundedAt/refundedBy/refundReason` 留痕并清空草稿；其余创建/取消/收费/退费/退药逻辑保持团队版本不变。
  - `resources/db/schema.sql`：在更新后的 `tech_order` 中新增 `draft_saved_at/draft_saved_by/voided_at/voided_by/refunded_at/refunded_by/refund_reason`；保留团队新增的 `settlement.cancel_*`、`medical_record.archived_at` 等变更；`data.sql` 无需改动。
  - `resources/application.yml`：在更新后的配置中追加 `app.ai.*` 段。
  - 未修改团队新增的 `dto/CreateSettlementCommand.java`、`dto/CancelSettlementCommand.java`、`domain/Settlement.java`、`SettlementStatus.CANCELLED`、`CashierSettlementController.cancel` 等。
- 前端：
  - 新增：`components/{PortalAiAssistant,TechResultForm,BusinessLogTimeline,TechOrderEditor}.vue`、`pages/staff/TechWorklist.vue`、`api/public/ai.ts`、`api/tech.ts`、`utils/{format,techResult}.ts`、`styles/tech-ai.css`、`e2e/lcj-flow.mjs`。
  - 合并修改：`layouts/PortalLayout.vue`（挂载 AI 助手）、`layouts/StaffLayout.vue`（`tech.workbench → /staff/tech/workbench`）、`router/index.ts`（医技工作台路由与三角色守卫）、`stores/auth.ts`（`defaultStaffPath` 支持医技角色直达工作台）、`main.ts`（引入 `tech-ai.css`）、`locales/zh-CN.ts`/`en-US.ts`（在更新后 387 键基础上补齐 170 键，总计 557 键，无键冲突）、`pages/staff/CashierSettlements.vue`（在团队已有 `CANCELLED` 筛选/展示/取消原因、支付方式保留原选定等更新之上，仅增加「医保卡（演示）」支付方式选项）。
  - 保留团队更新：`pages/staff/CashierReceipts.vue`、`pages/portal/PortalMySettlements.vue`、`scripts/api-smoke.py`、`his-frontend/e2e/smoke.mjs` 等未覆盖。
- 文档/脚本：`README.md`、`docs/公共接口清单.md`、`docs/AI公开接入预留说明.md`、`docs/李陈继-医技域与AI助手交付说明.md`、`scripts/tech-ai-smoke.py`、`docs/screenshots/lcj-*.png`。

## 4. 数据库变更与部署注意

- 本次新增 `tech_order` 的草稿/作废/退费留痕列属于历史基线变更；当前整合版已提供 `db/migrations/` + `update-db.bat` 增量迁移机制，后续新增列/索引/种子应按序号写迁移脚本并用 `update-db.bat` 应用，尽量不重置清库；全新环境可使用 `init-db.bat` 一次初始化后再执行 `update-db.bat`。
- 更新后的 `schema.sql` 已包含团队新增的 `settlement.cancel_reason/cancelled_by/cancelled_at` 与 `medical_record.archived_at`，重导后一并生效。
- `data.sql` 未改动；`tech_item` 仍为 6 条（检查 2/检验 2/处置 2，科室 4/5/6），`StartupCatalogValidator` 启动日志会打印 `TechItem dictionary validated: 6 items`。
- 种子 `registration.id=1` 仍为 `WAIT_CONSULTATION`；医生开立/作废申请要求 `IN_CONSULTATION`。范天辰医生域真实接诊接口 `POST /api/staff/outpatient/registrations/1/accept` 已上线；`tech-ai-smoke.py` 已优先调用该接口进入 `IN_CONSULTATION`，仅在脚本结束时用数据库直连恢复种子挂号单为 `WAIT_CONSULTATION`（缺少接诊接口的旧后端才回退数据库直连）。

## 5. 启动与演示步骤

1. 启动 MySQL 8.0.27（3306，root/123456）；双击 `his/init-db.bat` 重置数据库。
2. 构建/启动后端：`mvn -f his/pom.xml clean package` 后 `java -jar his/his-server/target/his-server-1.0.0.jar`（8080）；或 `his/start-backend.bat`。
3. 启动前端：`cd his/his-frontend && npm install && npm run dev`（5173）；或 `his/start-frontend.bat`。
4. 演示 AI 助手：打开 <http://127.0.0.1:5173/>（游客即可），点击右下角「AI 就医问答助手」→ 快捷问题「什么情况可以退号？」→ 查看知识库直答、引用来源、模式、免责声明与白名单动作按钮；右上角可切英文、主题、字号、老年模式；关闭再开聊天清空。
5. 演示医技：
   - `lab01 / Lab@2026` 登录 → 自动进入「医技工作台」→ 对「血常规」保存草稿 → 开始执行 → 填写检验结果（只填值，标签由表单拼装）与备注 → 正式提交并完成 → 切「已完成记录（只读）」查看正式结果与「操作留痕」。
   - `treat01 / Treat@2026` 可对「清创缝合」直接提交正式结果（种子已开始执行）。
   - `reg01 / Cashier@2026` 在「收费办理」对 `TO-DEMO-0001` 收费（可验证改选保留原选定方式、留痕，及三种支付方式）后，`check01` 可在工作台处理胸部 CT；`check01/lab01/treat01` 互相看不到其他科室/类型的申请；收费员在「退费办理」可看到未开始执行申请需勾选告知后才可退，已开始执行/已完成/已退费均被拦截。
   - 医生作废未缴费医技申请后：`TechOrder.voidUnpaid` 校验开立医生本人与 `WAIT_PAY`，同一事务调用 `SettlementAppService.cancelPendingByVoidedSource` 将待收费单置为 `CANCELLED`，收费单详情显示取消原因/时间，已取消单不可收费；已缴费申请只能走收费员退费。
6. 医生开立/作废：登录 `doctor01` 调用真实接诊接口 `POST /api/staff/outpatient/registrations/1/accept` 将挂号单 1 置为 `IN_CONSULTATION` 后，调用 `POST /api/staff/tech-orders` 与 `POST /api/staff/tech-orders/{id}/void`（或运行 `tech-ai-smoke.py` 自动验证；脚本结束恢复种子挂号单状态）。

## 6. 验证记录（基于更新后的 `his` 实测）

| 验证项 | 命令 | 结果 |
|---|---|---|
| 后端单元测试 | `mvn -f his/pom.xml test` | **54/54 通过**（更新后基线 14 项 + 李陈继新增 40 项） |
| 更新后团队接口冒烟 | 重建种子 + 重启后端后 `python his/scripts/api-smoke.py`（脚本未改动） | **35 passed, 0 failed**（含改选保留原选定方式、未作废来源不可取消、已收费不可取消、医技退费边界、退药联动等） |
| 李陈继范围接口冒烟 | 重建种子 + 重启后端后 `HIS_MYSQL=<mysql.exe> python his/scripts/tech-ai-smoke.py` | **91 passed, 0 failed** |
| 前端生产构建 | `cd his/his-frontend && npm run build` | 成功（Vite 构建通过） |
| 团队浏览器 E2E | 种子 + 后端 + 前端后 `cd his/his-frontend && npm run e2e`（脚本未改动） | **13 步全部 PASS** |
| 李陈继浏览器 E2E | 种子 + 重启后端 + 前端后 `cd his/his-frontend && node e2e/lcj-flow.mjs` | **7 步全部 PASS** |
| 截图证据 | `his/docs/screenshots/` | 原有 5 张 + `lcj-ai-zh-answer.png`、`lcj-tech-worklist-pending.png`、`lcj-tech-completed-readonly.png` |

### 接口冒烟覆盖要点（`tech-ai-smoke.py`，91 项）
- AI 16 项：四字段 `RestBean`、六字段 `AiAnswerVO`、中英文知识直答/引用/动作标签、涉医/提示注入/隐私/代办拒答、无命中兜底、空/超长输入 400、手机号不回显、第 11 次/分钟 429、前后 12 张业务表行数不变、无 `ai_%` 表、日志不含原手机号。
- 医技 73 项 + 审计 2 项：工作台隔离、跨科室/类型 403、字典只读过滤、草稿不写 `startedAt`、医生侧草稿恒 null、退费资格 `ELIGIBLE→STARTED_EXECUTION`、开始执行/重复开始、检验结果词校验、正式提交与草稿清空、完成后只读、留痕升序且不含正文、ROOT 只读留痕、收费闸门与收费后进入待办、处置/检查模板校验、医生开立（经 `createPendingSettlement` 生成收费单/明细）、作废（`voidUnpaid` + `cancelPendingByVoidedSource`，校验 `cancelReason/cancelledAt` 留痕）、BR-18 缺支付方式/重复项目/数量非法拒绝、作废/已缴费不可再次作废（400）、新开申请收费/退费联动与 `refundedAt/refundReason` 留痕。
- 审计 2 项：关键动作齐全、不记录草稿/结果正文。

## 7. 未验证项与后续交接

1. **真实 LLM_RAG 服务**：默认关闭；已用本地假 Provider 与 `com.sun.net.httpserver` loopback 验证成功/超时/异常/畸形 JSON/HTTP 500/非 HTTPS/伪造引用/跨语言/HTML/URL 等降级，但未配置真实第三方模型密钥；使用真实服务前须按 `app.ai.*` 注入环境变量并复核输出校验。
2. **医生工作台完整页面**：范天辰已实现接诊接口与工作台；`Registration` 经真实接诊进入 `IN_CONSULTATION` 后可复用 `TechOrderEditor.vue` 与接口清单第 9.1 节接口；`tech-ai-smoke.py` 已优先通过真实接诊接口验证开立/作废全链路，仅结束时用数据库直连恢复种子挂号单状态。
3. **FR-28 字典维护写界面**：已在 P1-B 教学候选中实现 ROOT 侧“医技项目维护”页面与 `GET /admin/all`、`POST`、`PUT` 接口（普通医生只读启用目录，收费员/医生写接口 403）；AP-02 正式业务口径仍待确认，后续如调整权限须走评审确认。
4. **高并发/多实例 AI 限流**：当前为单实例内存滑动窗口，未引入 Redis/MQ；多实例部署需网关或共享存储限流。`tech-ai-smoke.py` / `lcj-flow.mjs` 依赖后端重启清空限流计数，或等待 1 分钟窗口。
5. **更新后团队 README 的计数口径**：团队 README 原文写“接口冒烟 36 项”，实际 `api-smoke.py` 中 `check(...)` 调用为 35 个，本次实测输出为 `35 passed, 0 failed`；已在 README 测试表按实测结果修正。若后续新增断言请以实际运行输出为准。
