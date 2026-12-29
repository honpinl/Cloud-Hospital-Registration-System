# P1-C 排班运营教学候选验收摘要（2026-12-29）

完整设计与边界见[P1-C排班运营教学候选说明](../P1-C排班运营教学候选说明.md)。

## 核心交付

- ROOT侧栏新增“排班运营”页：状态/日期/科室/医生筛选，总号/已占/余号/挂号费/启停状态可视。
- 新开排班、调整总号源、停诊（原因必填）、复诊；所有变更写`business_log`审计。
- 排班接口全部仅ROOT；新增`admin.schedules`菜单码并加入ROOT种子；新增`uk_schedule_doctor_slot`唯一键。
- 停诊只阻止新挂号，**不自动取消/退费/改约已有挂号，不自动派发替诊**；已有预约原样保留，页面明确提示人工处理。

## 本机实测

| 验证 | 结果 |
|---|---:|
| 后端Maven单测（本机JDK17覆盖远端POM Java21） | 73/73 |
| 前端生产构建 | 1826模块 |
| P1-C新接口真实HTTP专项 | 12组 |
| ROOT页面真实Edge闭环 | 6项 |
| 原P1-A API回归 | 32/32 |
| 原P1-B API回归 | 32项 |
| 全角色smoke | ALL PASSED |

新接口专项检查了：ROOT/收费员/医生/匿名边界；重复排班及8类新开校验；真实公众预约3人占号25→22；低于已占拒绝；缩至已满3余0；停诊后3张已有RESERVED保留、公众/窗口新号源同时隐藏；复诊剩余不增；四类审计完整。真实Edge实际完成新开→20→30→停诊→复诊。

## 证据

- [真实HTTP检查结果](api-checks.txt)
- [真实Edge结果](edge-ui-checks.txt)
- [排班运营页面截图](schedules-overview.png)
- [新开/调号/停诊/复诊后截图](schedules-after-actions.png)

## 边界

已整合 main 的增量迁移机制：旧库运行 `update-db.bat` 即可幂等应用 `db/migrations/002_schedule_ops.sql` 补齐 `uk_schedule_doctor_slot`，不需要重建数据库；全新 `init-db.bat` 已在 schema/data 中包含该唯一键、ROOT 菜单与迁移记录（总计34表，含 schema_migration）。自动停诊名单/批量改约替诊、周排班模板、医生自主调班审批、分诊叫号、日结均未在本增量实现，分别是后续增量。规则是教学候选，需团队按PR评审确认。
