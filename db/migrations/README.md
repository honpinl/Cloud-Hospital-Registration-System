# 数据库增量迁移目录

本目录存放按版本号顺序执行的增量 SQL，用于在**保留现有业务数据**的前提下升级数据库结构或种子配置。

## 使用方式

在仓库根目录运行：

```bat
update-db.bat --no-pause
```

脚本会：

1. 自动查找 MySQL 客户端（`HIS_MYSQL` 环境变量、`..\..\HIS-MySQL`、`..\mysql`、`..\tools`）；
2. 若 `schema_migration` 表不存在则自动创建；
3. 按文件名顺序扫描本目录的 `*.sql`；
4. 跳过 `schema_migration` 中已记录的版本，只执行新增迁移；
5. 每个迁移成功后写入 `schema_migration(version, checksum, applied_at)`；失败则停止并返回非零退出码。

## 新增迁移约定

- 文件名格式：`<三位序号>_<说明>.sql`，例如 `002_add_something.sql`。
- 版本标识为去掉 `.sql` 的文件名，例如 `002_add_something`。
- 已执行过的迁移不要修改内容；校验值会记录在 `schema_migration.checksum` 中。
- 涉及菜单、种子字典等配置的变更请使用幂等写法（如 `INSERT ... ON DUPLICATE KEY UPDATE`、`UPDATE ... WHERE ...`），避免重复执行造成副作用。
- 涉及表结构变更时使用 `ALTER TABLE`（MySQL DDL 会隐式提交）；涉及业务数据迁移时建议在迁移文件内写好 `START TRANSACTION; ... COMMIT;`。
- 全新初始化（`init-db.bat`）会运行 `schema.sql` + `data.sql`，其中已经包含当前基线状态和所有已有迁移的记录；之后再运行 `update-db.bat` 只会执行尚未落库的新迁移。

## 已有迁移

| 版本 | 说明 |
|---|---|
| `001_dashboard_menu` | 向 ROOT 角色菜单追加 `admin.dashboard`，兼容旧库升级到数据可视化看板 |
| `002_schedule_ops` | 为 `schedule` 增加 `uk_schedule_doctor_slot(doctor_id, work_date, period)` 并向 ROOT 菜单追加 `admin.schedules`，兼容旧库升级到 P1-C 排班运营（均幂等） |
| `003_hospital_campus` | 新增成都院区 `hospital` 与院区公告 `hospital_announcement`，为 `department` 增加 `hospital_id`（既有科室默认主院区），并补充分院区示例科室、医生与排班；用于院区地图选择、院区消息与按院区挂号 |
| `004_real_hospital_directory` | 新增 `real_hospital`（6 家成都二甲及以上真实医院参考）与 `real_hospital_department`（官方公开科室及楼栋/楼层/区域位置，逐条保留来源链接与采集日期）；仅作就医指引参考，不代表医院官方挂号 |
| `005_remove_demo_hospitals` | 删除虚构的东软云医院院区表 `hospital` / `hospital_announcement` 及 `department.hospital_id`，并将原高新/城东模拟科室去院区化改名；保留教学模拟排班/挂号历史和 004 的真实医院参考表 |
| `006_longquanyi_hospitals_booking` | 真实医院参考锁定为成都市龙泉驿区二乙及以上 6 家（222 个官方公开科室、30 个官网公开位置）；`department` 增加 `real_hospital_id` / `real_department_id` 并关联 142 个教学模拟挂号科室；旧教学临床科室及其 91 条排班停用（保留历史挂号/通知/账号）；新增 142 个教学医生与 1988 条相对日期教学模拟排班 |
| `007_report_review` | A1报告版本：新增 `tech_report_version` / `tech_report_event` / `tech_report_alert`，并给门诊医生、检查/检验/处置医生追加 `reports.center` 菜单；用于结构化报告草稿、审核发布、版本替代及危急异常回传 |
| `008_priority_policy` | P2 FR-23教学模拟：`patient_priority_application`（自述类型、提交即自动通过、每人唯一当前类型）与 `patient_priority_event` 只追加审计；不新增员工角色/菜单，不联动收费或挂号 |
| `009_medication_review_summary` | A2药师审方与用药指导：`prescription_review`版本、`prescription_guidance`通过快照；B1 `patient_visit_summary`草稿/发布/修订版本；追加药师审方、医生诊后发布菜单，沿用原角色 |
| `010_hospital_floor_locations` | 依据医院官网公开楼层索引图片，为龙泉驿区第一人民医院（31 个科室）、《住院部电梯楼层索引》、区中医医院（33 个科室）《门急诊医技楼索引/住院楼索引》、四川省第三人民医院（24 个科室）《门诊楼层分布索引》补充官方公开位置；未列出科室保持官网未公开；区妇幼、省医东院、长江医院不变 |
| `011_fix_replacement_and_review_flow` | 修复 P1-B 替诊：为 142 位真实医院教学医生按医院建立主任/副主任/主治等级梯队，使同医院严格更高等级替诊候选可用（候选/发起同时限制同医院启用科室与启用医生）；修复 A2 审方：`prescription_review` 新增 `doctor_response` 独立保存医生回应、新增 `CANCELLED` 终态，医生作废未缴费处方时同步关闭待审记录并迁移历史数据 |
