# P1-C 排班/停诊/号源运营（2026-12-29 教学候选）

> 阶段：P1-B经评审合并后的第一个业务增量。**仅ROOT**可操作，属于在已确认的P1-B基线上新增的教学候选授权，不是宣称AP-02已由业务部门正式批准；正式规则仍需负责人复核。

## 1. 解决什么问题

P1-B前所有排班来自种子，`GET /api/staff/schedules`只读。现在可由ROOT通过真实页面维护出诊供给，不再需要改SQL造班。

本增量只做“供给运营”第一闭环：**开诊排班 → 调整总号源 → 停诊 → 复诊**。不修改既有挂号的医生/日期/价格，不自动退费、改约，不替代FR-18替诊流程。

## 2. 角色与接口

全部 `/api/staff/admin/schedules/**` 仅 `@RequireRole(ROLE)`；收费员、医生、医技、药房、匿名均拒绝。菜单码新增`admin.schedules`并只加入ROOT种子；菜单仍不等于接口授权，后端注解独立兜底。

| 方法 | 路径 | 用途 |
|---|---|---|
| GET | `/api/staff/admin/schedules?from=&to=&departmentId=&doctorId=&status=` | ROOT看全部（含停诊/历史），status=`ALL/ENABLED/DISABLED`；日期yyyy-MM-dd |
| POST | `/api/staff/admin/schedules` | 新开排班 `{doctorId,departmentId,workDate,period:"AM"\|"PM",totalSlots,registrationFee,reason?}` |
| PUT | `/api/staff/admin/schedules/{id}/slots` | 调整总号源 `{totalSlots,reason?}` |
| PUT | `/api/staff/admin/schedules/{id}/status` | 停诊/复诊 `{enabled:false\|true,reason}`；停诊原因必填 |

公开/窗口原有可预约查询仍只返回启用、未来、启用医生/科室的排班，共用同一`schedule`号源池。

## 3. 业务守卫

- **新开**：医生必须启用且角色为`OUTPATIENT_DOCTOR`；科室必须启用且等于医生所属科室；日期不早于今天；时段AM/PM；总号源整数1–200；挂号费非负、最多两位小数、不超过99999999.99；新开`total=remaining`且启用。
- **唯一性**：同一医生、日期、时段只允许一条排班（无论启停，数据库新增`uk_schedule_doctor_slot`兜底）；已停排班不能重新新建，使用复诊恢复。
- **调号**：行锁读取当前排班；`已占 = totalSlots - remainingSlots`，`新remaining = 新total - 已占`。新总号源不能低于已占；等于当前值返回409不写无意义审计；历史日期只读。
- **停诊**：行锁；原因必填≤200字；只把`enabled=false`。**已有挂号/收费/排班占号完全保留**，不自动取消、退费、改约、生成替诊或释放剩余号源。页面明确提示需人工走改约/替诊/跟进。停诊后新预约在公众与窗口同时隐藏；并发已占号由既有行锁/条件更新保护。
- **复诊**：仅未来/今日，`enabled=true`，剩余号源原样保持，不凭空补号。
- **审计**：`business_log`新增业务类型`SCHEDULE`。动作：`SCHEDULE_CREATE`、`SCHEDULE_ADJUST_SLOTS`、`SCHEDULE_CLOSE`、`SCHEDULE_REOPEN`，写操作人、旧/新值、原因和余号保留/影响预约数；只追加不改历史。
- 不开放：医生资料、科室/价格总表、历史排班改日期/医生、自动取消/退费、自动批量替诊、班次模板、医保/财务规则。

## 4. 页面

ROOT侧栏“排班运营” → `/staff/admin/schedules`（`AdminSchedules.vue`）。

- 筛选状态/日期区间/科室/医生；表格显示日期、上下午、科室、医生、总号源、已占/待用、挂号费、启停状态；
- “新开排班”弹窗：选医生自动带出所属科室；日期默认明天；AM/PM、总号源、挂号费、可选开诊说明；
- 行内“调号源”弹窗显示已占用与下限；“停诊”必须填原因，“复诊”二次确认；
- 历史日期按钮禁用，页面顶部提示教学候选边界。

## 5. 本轮实测

- Maven本机JDK17覆盖远端POM Java21：**73/73**，BUILD SUCCESS；前端构建**1826模块**。
- 真实HTTP新接口专项：**12组通过**。含：ROOT全量列表与三档越权；新开校验8类；真实公众预约3人占号25→22；调号低于已占3→2被拒且不变；缩到正好3余0；停诊无原因拒、有原因成功后已有3张RESERVED仍在，公众/窗口同时查不到；复诊余号仍0；审计链CREATE→ADJUST_SLOTS→CLOSE→REOPEN齐全。
- 真实Edge：**6组通过**。ROOT侧栏新入口→规则提示→新开真实医生→总号20→调整30→停诊必填原因→复诊；收到成功消息、弹窗关闭、页面刷新与API/DB一致，无console/page异常。
- 回归：原P1-A API32/32、P1-B API32项、全角色smoke ALL PASSED；全新 schema 为34表（含 schema_migration）并包含新唯一键/ROOT菜单。
- 证据：`docs/p1c-acceptance-20261229/`（摘要、2张真实截图）。

## 6. 边界与后续

- 这是教学候选第一增量，建议组员/负责人复核后再作为正式业务口径；没有真实排班人员、考勤、工时合规或医院HR集成。
- 停诊不会替患者自动处理：后续应将“停诊→待处理名单→逐个改约/转替诊→人工跟进”做成显式运营任务；当前保留原FR-18人工发起/接受链路并明确提示。
- 尚未做批量周排班模板、跨科室多点执业、医生自主申请调班/审批、叫号、日结。按路线图依次推进。
- 已与合并后的 main（含数据看板与增量迁移机制）整合：新增 `db/migrations/002_schedule_ops.sql`，可通过 `update-db.bat` 在不重建、不清空现有数据的情况下幂等补齐 `uk_schedule_doctor_slot`；全新 `init-db.bat` 已在 schema/data 中包含该唯一键与迁移记录。`init-db.bat` 的 MySQL 路径查找与 `--no-pause` 也已在整合时修正。
