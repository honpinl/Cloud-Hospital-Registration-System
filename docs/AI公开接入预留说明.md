# P1 受控 AI 就医问答助手——公众端公开接入预留说明

> 依据：《需求优先级与开发路线图》V1.1 第 9.1 节（胡开鑫“配合李陈继的 `FR-34` 路由挂载”）、《命名与模型约定》V1.2 第 4.4/7.5/8.2 节、《AI 就医问答助手方案》V1.0。  
> 主责：李陈继（后端 `AiQaAppService`、`AiKnowledgeBase`、可选模型适配与 `PortalAiAssistant.vue`）；范天辰（问答范围/拒答口径/双语内容审校）；胡开鑫（公众端挂载位置、公开路由与白名单映射）；张鹏飞（安全/无写库/降级回归）。  
> 当前状态：**已按本说明完成集成**——后端 `com.neusoft.his.ai.**` + `PublicAiQaController`、前端 `PortalLayout.vue` 挂载 `PortalAiAssistant.vue`、`src/api/public/ai.ts`、`ai.*` 中英文词条、`app.ai.*` 配置与 19 条知识库均已落地；详见 `docs/李陈继-医技域与AI助手交付说明.md`。在线模型仍默认关闭，不将 AI 作为 P0 主链依赖。

## 1. 后端接口约定（由李陈继实现）

- 唯一入口：`POST /api/public/ai/qa`，游客与公众账号均可调用；不经过员工通道，不携带/读取账号、病历、患者或业务 Id。
- 入参 `AskAiQuestionCommand`：`{ question: string(1~300 字符), language: 'zh-CN' | 'en-US' }`。
- 出参沿用 `RestBean` 四字段：`list=[AiAnswerVO]`、`totalCount=1`、`msg` 本地化提示、`status` 沿用约定（200/400；同客户端超出限流为 429，HTTP 仍 200，与其他接口失败语义一致）。
- `AiAnswerVO`：`answerText`、`language`、`answerMode`（`KNOWLEDGE_BASE` / `LLM_RAG`）、`citedKnowledgeKeys[]`、`suggestedActions[]`、`disclaimer`。
- `AiSuggestedActionVO`：`{ routeKey, label }`，`routeKey` 只允许 `AiRouteKey` 白名单。
- 不新增业务表、不写 `business_log`、不持久化问答原文、不调用任何业务写服务或业务 Mapper。

## 2. 公众端挂载位置（已按此接入）

1. 组件位置：`PortalAiAssistant.vue` 放在 `his-frontend/src/layouts/PortalLayout.vue` 的 `<main>` 之后作为可折叠悬浮入口（仅公众端布局，不进入 `StaffLayout.vue`）。
2. API 模块：`his-frontend/src/api/public/ai.ts` 导出 `askAiQuestion(command)`，使用现有 `src/api/http.ts`（自动带 `Accept-Language`，请求另带 `X-Language` 以优先于全局语言偏好拦截器；不要求登录令牌）。
3. 语言与显示偏好：直接使用现有 `usePreferenceStore()`（`language`、`theme`、`fontSize`、`elderlyMode`）与 CSS 变量；组件不新建 Pinia 存储、不写 `localStorage`，当前会话消息仅保存在组件内存。
4. 页面提示白名单映射（前端唯一映射表，禁止任意 URL / 自动跳转 / 自动提交）：

| `AiRouteKey` | 前端路由 | 说明 |
|---|---|---|
| `SCHEDULE_SEARCH` | `/` | 查号源/预约挂号入口 |
| `MY_REGISTRATIONS` | `/my-registrations` | 我的挂号/退号入口（需登录，守卫会引导登录） |
| `PREFERENCES` | `/preferences` | 语言、主题、字号、老年模式偏好设置 |

5. 交互边界：悬浮入口不得遮挡“预约/退号/登录”等主操作；窄屏与大字号下可折叠；点击建议只做路由跳转提示，不执行任何业务写动作；回答固定展示 `disclaimer` 与 `answerMode` 标识。
6. i18n：使用 `ai.*` 词条（`ai.title`、`ai.disclaimer`、`ai.mode.KNOWLEDGE_BASE`、`ai.action.MY_REGISTRATIONS` 等），中英文同时补齐，不按语言复制页面。

## 3. 接入验收清单（已完成并留有验证证据）

- [x] `PortalLayout.vue` 仅挂载一次 `PortalAiAssistant`，员工端布局不出现。
- [x] `src/api/public/ai.ts` 只调用 `POST /api/public/ai/qa`，不调用任何 `/api/staff/**` 或业务写接口。
- [x] `routeKey → 路由` 映射与上表一致，未知 `routeKey` 忽略且不报错（映射表 `PORTAL_ROUTE_BY_KEY` 只读取固定三键）。
- [x] 断网/后端 AI 未配置/返回降级时，组件仍展示 `KNOWLEDGE_BASE` 或安全拒答，不阻塞公众端挂号、退号、凭据等主链（`tech-ai-smoke.py` 91 项含拒答/兜底/限流/无写库；`lcj-flow.mjs` 验证游客问答与白名单跳转）。
- [x] 主题切换、三档字号、老年模式、中英文切换下入口与面板沿用既有 `--color-*`/字号/主题变量（`tech-ai.css` 补充 AI 渐变/遮罩变量，`html.elder-mode` 下放大控件）；中英文词条与来源标签均已本地化。
- [x] 不把问答原文写入 `localStorage`/`sessionStorage`，不把模型密钥放入前端产物（`lcj-flow.mjs` 对比打开/关闭前后浏览器存储一致；`AiQaAppServiceTest` 断言服务无业务/Mapper 依赖）。
- [x] 回归：`npm run build`、`npm run e2e`（原有 13 步）、`node e2e/lcj-flow.mjs`（新增 7 步）、`scripts/api-smoke.py`（按更新后的脚本实测 35 项通过）、`scripts/tech-ai-smoke.py`（91 项）、`mvn test`（54 项）均通过。

## 4. 启用真实大模型（LLM_RAG，可选增强）

> 默认关闭。不配置时始终保持离线知识库直答；配置后仅对命中审定知识的流程问题由大模型增强表达，事实依据仍以 `resources/ai/knowledge-base.json` 为上限。

1. 准备一个 **OpenAI-compatible** 对话补全服务（`POST {base-url}/chat/completions`），例如 DeepSeek `https://api.deepseek.com/v1`、通义千问兼容模式 `https://dashscope.aliyuncs.com/compatible-mode/v1`、智谱、Moonshot、OpenAI，或本机 Ollama `http://127.0.0.1:11434/v1` / vLLM。确认服务支持 `Authorization: Bearer <key>` 与模型名。
   - **OpenCode Go 提供的 DeepSeek**：`base-url: https://opencode.ai/inference/go/openai/v1`，`model: deepseek-v4.1-flash`，`timeout-ms: 15000` 或 `20000`（实测单次约 3～5 秒）。OpenCode Go 网关要求客户端自带非通用 HTTP 库名的 `User-Agent`（默认 `his-ai-qa/1.0`，可用 `app.ai.user-agent` / `APP_AI_USER_AGENT` 修改）和聊天请求的 `x-opencode-session` 会话头；服务端对 `opencode.ai` 域名自动附加稳定会话 ID，无需手工配置。普通 OpenCode（按余额计费）端点为 `https://opencode.ai/inference/openai/v1`，Go 订阅密钥请使用带 `/go/` 的端点。
2. 复制模板并填写（该文件已被 `.gitignore` 忽略，**不要提交真实密钥**）：

   ```bat
   copy his-server\src\main\resources\application-local.example.yml his-server\src\main\resources\application-local.yml
   ```

   ```yaml
   app:
     ai:
       llm-enabled: true
       base-url: "https://api.deepseek.com/v1"   # 以服务商文档为准
       model: "deepseek-chat"
       api-key: "你的密钥"
       timeout-ms: 8000
       allow-insecure-loopback: false            # 仅本机 HTTP 服务（如 Ollama）改为 true
   ```

   也可以不建文件，直接设置环境变量（优先级高于 yml）：`APP_AI_LLM_ENABLED=true`、`APP_AI_BASE_URL`、`APP_AI_API_KEY`、`APP_AI_MODEL`，可选 `APP_AI_TIMEOUT_MS`、`APP_AI_RATE_LIMIT_PER_MINUTE`、`APP_AI_ALLOW_INSECURE_LOOPBACK`、`APP_AI_TRUST_FORWARDED_FOR`。
3. 重新打包并启动：`mvn -f his/pom.xml -DskipTests package` 后运行 `his/start-backend.bat`（已带 `--spring.profiles.active=local`，读取 `application-local.yml`）。若用环境变量，按原方式 `java -jar his-server/target/his-server-1.0.0.jar` 启动即可。
4. 验证：在公众端打开「AI 就医问答助手」提问「挂号后怎么退号？」，响应 `answerMode` 为 `LLM_RAG`，界面显示“受控模型增强”；提问涉医问题（如“帮我诊断并开降压药”）仍固定拒答且不调用模型。
5. 兼容与降级：部分 OpenAI-compatible 服务不支持 `response_format`，服务端收到 HTTP 400/422 时会去掉该字段重试一次（仍依赖固定系统提示词约束 JSON，服务端继续校验引用子集、语言、长度、无 HTML/URL）；仍失败、超时、限流或配置不完整时自动降级为 `KNOWLEDGE_BASE`，不向前端泄露密钥、内部提示词或原始错误。
6. 安全提醒：密钥只放后端本机配置或环境变量，不入库、不进前端构建产物、不写日志与截图；公网服务必须使用 HTTPS（`allow-insecure-loopback=true` 只放行 localhost/127.0.0.1/::1 的 HTTP 本机测试）。开启前请确认课程/教师允许向外部模型服务发送脱敏后的流程问题与公开审定知识。

### 4.3 在线模式下的回答路由（未命中知识也交给模型）

- **命中审定知识的问题**：把脱敏问题 + 最多 3 条审定条目交给模型，要求带引用键的结构化 JSON；通过校验返回 `answerMode=LLM_RAG` 并展示引用来源，失败降级为 `KNOWLEDGE_BASE` 直答。
- **未命中审定知识的问题**（常识、学习、闲聊、天气等）：在线模型启用时同样把脱敏后的当前问题与语言交给模型做通用回答——系统提示词允许非医疗/非业务办理的通用问题，但禁止编造医院规则、诊断/用药建议、读取或修改个人数据、输出 HTML/脚本；服务端校验非空、长度 ≤ `max-answer-length`、语言一致、无 HTML 与脚本 URI；通过后返回 `answerMode=LLM_RAG`、`citedKnowledgeKeys=[]`、`suggestedActions=[]`，前端显示“受控模型增强 / 通用模型回答 · 未引用审定知识条目”。模型未启用或调用失败仍回退离线安全兜底。
- **仍固定拒答、不调用模型**（安全底线）：急症/紧急不适；病情诊断、解读检查结果/病历、开药或剂量建议；提示注入/索要提示词或密钥/要求调用工具；索要他人或个人隐私记录；要求代办挂号/缴费/退号/退费/退药等业务。这些返回 `KNOWLEDGE_BASE` 固定安全文案。
