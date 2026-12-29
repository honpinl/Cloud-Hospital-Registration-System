# 张鹏飞 · PR #2（P1-B 阶段验收交付）复核结论（2026-12-29）

> 复核对象：`honpinl/Cloud-Hospital-Registration-System` PR #2 `feat/p1b-acceptance-20261229`（`d21c57d0`，提交人 LF-7931）
> 复核请求：PR 描述中「请组员在拉取后重点复核：AP-01 药房目录与 P1B 角色菜单/语言词条共存；完整药房流程与 API 在当前整合快照上复跑」
> 复核方式：下载 PR #2 快照，叠加张鹏飞 D4 增量（3 个 D4 脚本 + D-06 窄屏适老化修复 + 验收文档/截图）后，在本机 Java 21 / MySQL 8.0.44 / Chrome headless 上实测；**未修改 PR #2 分支与 `main`**。

## 1. AP-01 与 P1-B 共存静态核对

| 核对项 | 结果 |
|---|---|
| `DrugCatalogCommand.java`、`POST/PUT /api/staff/drugs`、`DrugStockAppService.createDrug/updateDrug` | 完整保留 |
| `PharmacyWorkbench.vue` 6 页签（含药品目录维护）、`api/pharmacy.ts` | 完整保留 |
| `pharmacy-smoke.py`（96 项）、`pharmacy-flow.mjs`（8 步）、`zpf-pharmacy-catalog.png` | 完整保留 |
| 中英 locale AP-01 词条（各 3 项关键键及 29+29 语言键）、`MessageService` 17 条 `pharmacy.catalog.*` | 完整保留 |
| `pom.xml` Java 21、33 张表含药房 CHECK 约束（`chk_drug_price` / `chk_prescription_item_quantity` / `chk_stock_flow_type`） | 完整保留 |

## 2. 实测回归结果（PR #2 快照 + D4 增量）

| 验证项 | 结果 | 说明 |
|---|---:|---|
| `mvn clean package`（Java 21） | **71 tests, 0 failures, 0 errors** | 与 PR 描述一致 |
| `vite build` | 成功 | 1822 模块级构建通过 |
| `pharmacy-smoke.py`（AP-01 + 药房域） | **96 passed, 0 failed** | AP-01 药品目录维护与 P1-B 菜单/词条共存无冲突 |
| `api-smoke.py` / `tech-ai-smoke.py` | **35/35**、**91/91** | 团队与医技 AI 回归全绿 |
| `doctor-pharmacy-integration.py` | **15/15** | 医生→收费→药房→收费跨域闭环全绿 |
| `d4-reverse-closure.py`（D4 逆向闭环） | **32 passed, 0 failed** | 退号退费、库存不足零副作用、两阶段退药、职责分离 |
| `d4-ai-fallback-check.py`（在线模型不可达降级） | **24 passed, 0 failed** | 无密钥/堆栈泄露、业务表不变 |
| `ai-safety-e2e.mjs`（AI 安全与多端矩阵） | **38 passed, 0 failed** | 含 D-06 390px 老年特大字号溢出修复复验 |
| `pharmacy-flow.mjs` / `doctor-flow.mjs` / `smoke.mjs` | **8/8**、**6/6**、**ALL PASSED** | 独立演示链路可用 |
| `lcj-flow.mjs` | **未通过（已知暂缓）** | 旧选择器 `查询号源并预约` 超时；PR #2 描述已注明「`lcj-flow.mjs` 旧选择器按用户决定暂缓；未作为通过项」，非本次合并引入 |

## 3. 结论与建议

- **AP-01 药房目录与 P1-B 全部共存无冲突**，完整药房流程与 API 在 PR #2 整合快照上复跑通过；D4 逆向闭环、AI 降级与适老化多端矩阵亦全绿。
- 建议合并 PR #2 时保留我方 D4 分支中的 `PortalLayout.vue` 窄屏适老化溢出修复（D-06）与 3 个 D4 验证脚本；合并后按 `init-db.bat` 重置 33 表再运行回归。
- `lcj-flow.mjs` 旧选择器需由李陈继按 PR 描述后续更新，不作为本次复核通过项。
