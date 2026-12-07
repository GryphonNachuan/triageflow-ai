# TriageFlow AI — 项目架构与开发规范文档 (SPEC.md)

## 1. 项目概述 (Overview)

**项目名称**：TriageFlow AI（AI 智能工单与日志诊断平台）  
**核心定位**：面向出海 SaaS、智能硬件及 B2B 软件团队的轻量级排障工作台，打通技术支持工程师（TSE）与内部研发（R&D）之间的日志排查、知识库溯源与英文客户沟通闭环。  

### 1.1 核心业务场景
1. **客户中/英文反馈 + 杂乱日志快速分诊**：上传 `.log` 文件或粘贴原始日志，自动脱敏敏感信息（PII）并降噪，结合知识库（RAG）输出**内部研发中文简报**与**支持中/英双语切换的客户回复草稿**。
2. **工单升级（L2 → L3）防扯皮交接**：自动提取时间窗口、核心异常堆栈、Request-ID 与排查命令，生成标准化的 Markdown/Jira 交接单。
3. **离线大日志包分析**：流式读取大文件并聚类 `ERROR/WARN` 核心报错，避免超出 LLM 上下文限制。
4. **知识库沉淀飞轮**：支持对诊断结果标记反馈，并将已解决的高质量工单**一键转化为标准 RCA Markdown 文档**，自动切片并写入向量库。

### 1.2 MVP 边界（明确不做）
- **不做**自由多轮对话聊天框（聚焦单次精准分诊、语气重生成与知识库沉淀闭环）。
- **不做**重型微服务拆分与独立 Redis 集群（单机轻量部署，限流使用 Caffeine 本地缓存）。

---

## 2. 技术栈与 Monorepo 规范

### 2.1 技术选型清单
- **前端**：Vue 3 (Composition API) + TypeScript + Vite + Tailwind CSS + Element Plus + `vue-i18n`（中英双语，**默认英文 `en-US`**）
- **后端**：Java 21 + Spring Boot `3.4.x` + MyBatis-Plus + Spring Security (JWT) + Caffeine（限流）
- **AI 编排层**：Spring AI `1.1.x`（BOM 统一管理版本，适配 Spring Boot 3.x）
  - Chat / Embedding Starter：`org.springframework.ai:spring-ai-starter-model-openai`
  - Vector Store Starter：`org.springframework.ai:spring-ai-starter-vector-store-pgvector`
- **模型服务商**：硅基流动（SiliconFlow，OpenAI 兼容协议，国内直连）
  - Chat 模型：`deepseek-ai/DeepSeek-V3.2`
  - Embedding 模型：`BAAI/bge-m3`（固定 **1024 维**，中英文混合检索，免费额度）
- **数据库**：PostgreSQL 16 + `pgvector` 扩展（官方镜像 `pgvector/pgvector:pg16`）
- **部署**：单机 Docker Compose（Nginx 反向代理 + Vue 静态资源 + Spring Boot 容器 + PostgreSQL 容器）

### 2.2 给 Coding Agent 的关键避坑约束 (CRITICAL)
1. **Spring AI + 硅基流动配置陷阱**：
   - `spring.ai.openai.base-url` 必须填 `https://api.siliconflow.cn`（**不要加 `/v1` 后缀**，Spring AI 会自动拼接 `/v1/chat/completions` 和 `/v1/embeddings`）。
   - `spring.ai.vectorstore.pgvector.dimensions` 必须显式配置为 `1024`，`initialize-schema` 设为 `false`（由本项目 `init.sql` 统一建表）。
2. **依赖坐标**：使用 Spring AI 1.0+ 规范后的新坐标（`spring-ai-starter-model-openai` 与 `spring-ai-starter-vector-store-pgvector`），切勿使用已废弃的旧里程碑坐标。
3. **环境变量安全**：所有 API Key、数据库密码、JWT Secret 必须通过 `.env` 注入，严禁硬编码在代码或 `application.yml` 中。

### 2.3 Monorepo 目录结构
```text
triageflow-ai/
├── backend/                     # Spring Boot 3 后端
│   ├── src/main/java/com/triageflow/
│   │   ├── config/              # Security, Spring AI, Caffeine, CORS
│   │   ├── controller/          # Auth, Triage(SSE), KB, Presets
│   │   ├── service/             # 业务逻辑
│   │   ├── pipeline/            # PII脱敏、日志降噪、Markdown切片
│   │   ├── mapper/              # MyBatis-Plus Mapper
│   │   ├── model/               # Entity, DTO, VO, AI Structured Output Record
│   │   └── common/              # 统一返回体、全局异常处理、限流切面
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── prompts/             # System Prompt 模板文件
│   ├── Dockerfile
│   └── pom.xml
├── frontend/                    # Vue 3 + TS 前端
│   ├── src/
│   │   ├── api/                 # Axios 封装 + fetch-event-source (SSE)
│   │   ├── components/          # Stepper, RdBriefCard, EmailDraftCard, RoleSwitcher
│   │   ├── locales/             # en-US.ts, zh-CN.ts
│   │   ├── stores/              # Pinia (auth, locale, triage)
│   │   └── views/               # WorkspaceView, KbManageView, HistoryView
│   └── package.json
├── knowledge-base/              # 预置的英文 RCA Markdown 知识库种子文档
│   ├── 01-nginx-504-timeout.md
│   ├── 02-webhook-hmac-failure.md
│   └── 03-ios-webview-clipboard.md
├── docker/
│   ├── init.sql                 # PostgreSQL 建表与初始化种子数据
│   ├── nginx.conf               # 前端托管 + API 反向代理（含 SSE 防缓冲配置）
│   └── docker-compose.yml
├── docs/
│   └── SPEC.md                  # 本文档
├── .env.example                 # 环境变量模板（提交至 Git）
├── .gitignore                   # 必须忽略 .env
└── README.md                    # 全英文项目展示与架构图
```

### 2.4 环境变量配置规范 (`.env` & `.env.example`)
在 Phase 1 初始化仓库时，Agent 需在根目录生成 `.env.example` 模板并将 `.env` 加入 `.gitignore`。开发者在本地启动前，复制 `.env.example` 为 `.env` 并填入真实密钥：

```env
# === SiliconFlow (Spring AI OpenAI-Compatible) ===
SILICONFLOW_API_KEY=sk-your-siliconflow-api-key
SILICONFLOW_BASE_URL=https://api.siliconflow.cn
SILICONFLOW_CHAT_MODEL=deepseek-ai/DeepSeek-V3.2
SILICONFLOW_EMBEDDING_MODEL=BAAI/bge-m3

# === PostgreSQL 16 + pgvector ===
POSTGRES_HOST=localhost
POSTGRES_PORT=5432
POSTGRES_DB=triageflow
POSTGRES_USER=triageflow_user
POSTGRES_PASSWORD=change_me_in_dev

# === Security & Rate Limit ===
JWT_SECRET=change_me_to_at_least_32_chars_random_secret
TRIAGE_DAILY_QUOTA=50
```

- **Spring Boot 读取方式**：在 `application.yml` 中使用 `${ENV_VAR:default}` 占位符引用上述变量（本地开发可配合 IDE EnvFile 插件或 Docker Compose `env_file` 注入）。
- **安全红线**：`.env` 严禁提交至 Git 仓库，所有密钥仅在开发/部署阶段于本地或服务器配置。

---

## 3. 核心工程管道设计 (Core Pipelines)

### 3.1 诊断主链路（SSE 分步推送）
当用户提交“客户英文描述 + 原始日志（文本或 `.log` 文件，最大 5MB）”时，后端通过 `SseEmitter` 异步执行以下 4 步，并在每步开始/完成时推送进度事件：

1. **Step 1: PII 敏感信息脱敏 (`PiiMaskingService`)**
   - 流式逐行处理，使用预编译正则替换以下敏感信息，并统计脱敏项数量（展示给前端）：
     - IPv4 地址 → `[REDACTED_IP]`
     - 邮箱地址 → `[REDACTED_EMAIL]`
     - JWT (`eyJ[a-zA-Z0-9_-]+\.[a-zA-Z0-9_-]+\.[a-zA-Z0-9_-]+`) → `[REDACTED_JWT]`
     - Bearer Token / API Key (`sk-[a-zA-Z0-9]{16,}`, `Bearer\s+\S+`) → `[REDACTED_SECRET]`
     - 手机号/密钥键值对 (`password=...`, `secret=...`) → `[REDACTED_CREDENTIAL]`
2. **Step 2: 日志降噪与特征提取 (`LogDenoisingService`)**
   - 过滤纯 `DEBUG` / 普通 `INFO` 行，优先保留 `ERROR`、`WARN`、`FATAL`、`Exception`、`Caused by`、`502/504/500/401/403` 及其前后 3 行上下文。
   - 正则提取高频元数据：`Request-ID` / `Trace-ID`、HTTP 状态码、最早/最晚报错时间戳。
   - 堆栈去重与长度截断（确保送入 LLM 的日志摘要不超过 6,000 字符）。
3. **Step 3: RAG 知识库向量检索 (`KbSearchService`)**
   - 拼接“客户问题描述 + 核心异常行”作为 Query，调用 Spring AI `VectorStore.similaritySearch()`：
     - `topK = 3`
     - `similarityThreshold = 0.55`
   - 提取命中的文档标题、片段内容与相似度分值。
4. **Step 4: 双视角结构化生成 (`DiagnosisAiService`)**
   - 组装 System Prompt + 脱敏降噪日志 + RAG 命中片段，调用 Spring AI `ChatClient`（开启 JSON Mode / `.entity(DiagnosisResult.class)`）。
   - 若反序列化失败，自动执行 1 次重试；仍失败则降级返回纯文本兜底。
   - 将工单结果持久化至 `triage_ticket` 表，推送最终 `result` 事件并关闭 SSE。

### 3.2 公网 Demo 防刷与成本熔断 (`RateLimitGuard`)
- 基于 Caffeine 本地缓存实现双重防护：
  1. **单 IP 限流**：每个 IP 每小时最多触发 **5 次**真实 LLM 调用（预设一键演示按钮若命中缓存结果不计入额度）。
  2. **全局每日熔断**：全站每日真实 LLM 调用上限 **50 次**（可通过环境变量 `TRIAGE_DAILY_QUOTA` 配置）。
  3. **超限降级**：触发限流时返回友好提示，并允许用户查看预设场景的 Mock 诊断结果，确保面试官永远不会看到白屏或 500 报错。

### 3.3 认证与权限模型（免登录直入 + JWT/RBAC）
- **免登录游客体验**：首页打开即可直接以 `GUEST_TSE` 身份体验诊断和 3 个一键演示场景，无需注册。
- **轻量级 JWT + RBAC**：保留 `/api/v1/auth/login` 标准登录与 `ADMIN` / `TSE` 角色校验：
  - `TSE`（含游客）：提交诊断、切换邮件语气、提交反馈、查看历史记录。
  - `ADMIN`：在 `TSE` 权限基础上，拥有知识库文档的**上传、编辑、删除、重新向量化**以及**将工单沉淀为知识库**的权限。
- **演示角色一键切换**：前端顶部导航栏提供 `Demo Role Switcher`（`TSE` / `Admin` 一键切换，调用后端 `/api/v1/auth/demo-switch` 签发对应角色的短期 JWT），方便面试官无缝测试权限拦截与知识库管理。

---

## 4. 数据库设计 (PostgreSQL 16 + pgvector)

文件位置：`docker/init.sql`

```sql
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 1. 用户表（支持标准登录与演示角色切换）
CREATE TABLE sys_user (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN', 'TSE')),
    display_name VARCHAR(64),
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

-- 2. 知识库文档主表（管理 Markdown 元数据）
CREATE TABLE kb_document (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,          -- 如: Nginx, Auth, Database, Mobile, Webhook
    tags VARCHAR(255),                      -- 逗号分隔标签
    content_md TEXT NOT NULL,               -- 原始英文/双语 RCA Markdown 内容
    chunk_count INT DEFAULT 0,
    source_ticket_id BIGINT,                -- 若由工单沉淀而来，记录来源 ID
    created_by VARCHAR(64),
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);

-- 3. Spring AI PgVectorStore 标准向量表（1024 维适配 BAAI/bge-m3）
CREATE TABLE vector_store (
    id UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    content TEXT,
    metadata JSONB,                         -- 必含 {"kb_doc_id": 1, "title": "...", "category": "..."}
    embedding VECTOR(1024)
);

CREATE INDEX idx_vector_store_embedding ON vector_store
USING HNSW (embedding vector_cosine_ops);

-- 4. 诊断工单记录表
CREATE TABLE triage_ticket (
    id BIGSERIAL PRIMARY KEY,
    ticket_no VARCHAR(32) NOT NULL UNIQUE,  -- 如: TF-20261206-001
    customer_issue TEXT NOT NULL,           -- 客户英文描述
    raw_log_summary TEXT,                   -- 脱敏+降噪后的日志摘要（严禁存未脱敏原文）
    pii_masked_count INT DEFAULT 0,         -- 本次脱敏替换计数
    extracted_trace_ids JSONB,              -- 提取出的 Request-ID / Trace-ID 列表
    matched_kb_docs JSONB,                  -- 命中的知识库引用 [{docId, title, score}]
    rd_brief_json JSONB,                    -- 研发中文简报结构化 JSON
    customer_email_en TEXT,                 -- 英文客户回复草稿
    email_tone VARCHAR(20) DEFAULT 'FORMAL',-- FORMAL | APOLOGETIC | CONCISE
    feedback_status VARCHAR(20) DEFAULT 'NONE', -- NONE | ACCURATE | INACCURATE
    promoted_to_kb BOOLEAN DEFAULT FALSE,
    created_by VARCHAR(64) DEFAULT 'guest',
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP
);
```

---

## 5. 核心 API 契约与 SSE 事件协议

所有非流式接口统一返回结构：`{ "code": 200, "message": "ok", "data": ... }`

### 5.1 认证与演示切换
- `POST /api/v1/auth/login`：标准用户名密码登录，返回 JWT。
- `POST /api/v1/auth/demo-switch`：入参 `{ "role": "ADMIN" | "TSE" }`，直接返回对应演示账号的 JWT。

### 5.2 诊断与工单管理
- `GET /api/v1/triage/presets`：获取 3 个内置一键演示场景（Webhook 验签失败 / MySQL 慢查询引发 504 / iOS WebView 剪贴板兼容），返回中英双语标题（`title` / `titleZh`）与双语客户问题描述（`customerIssue` / `customerIssueZh`）。
- `POST /api/v1/triage/analyze`（**`Content-Type: multipart/form-data`**，响应 **`text/event-stream`**）
  - 入参：`customerIssue` (String, 必填, 支持中/英文), `logText` (String, 选填), `logFile` (MultipartFile, 选填, ≤5MB), `tone` (`FORMAL|APOLOGETIC|CONCISE`), `replyLanguage` (`EN|ZH`, 默认 `EN`), `uiLocale` (`en-US|zh-CN`, 控制 SSE 步骤提示语言), `presetKey` (String, 选填)
  - **SSE 事件规范**：
    ```text
    event: step
    data: {"step": 1, "code": "PII_MASKING", "status": "DONE", "message": "Masked 14 sensitive items (IP/JWT/Email)"}

    event: step
    data: {"step": 2, "code": "LOG_DENOISING", "status": "DONE", "message": "Reduced 2,400 lines to 38 core error lines"}

    event: step
    data: {"step": 3, "code": "RAG_RETRIEVAL", "status": "DONE", "message": "Matched 2 knowledge base articles"}

    event: step
    data: {"step": 4, "code": "LLM_GENERATION", "status": "RUNNING", "message": "Generating R&D brief & English reply..."}

    event: result
    data: { ...完整 TicketDetailVO JSON... }

    event: done
    data: {"ticketId": 101}
    ```
- `POST /api/v1/triage/tickets/{id}/regenerate-email`：入参 `{ "tone": "APOLOGETIC" | "CONCISE" | "FORMAL", "language": "EN" | "ZH" }`，支持一键切换语气与回复语言（英文 / 中文）重新生成客户回复草稿。
- `POST /api/v1/triage/tickets/{id}/feedback`：入参 `{ "status": "ACCURATE" | "INACCURATE" }`。
- `POST /api/v1/triage/tickets/{id}/promote-kb`（需 `ADMIN` 权限）：支持两段式审核入库——先以 `previewOnly: true` 调用 LLM 生成标准英文 RCA Markdown 草稿供 Admin 审阅与编辑（`title`、`category`、`tags`、`contentMd`），确认后再以 `previewOnly: false` 写入 `kb_document` 与 `vector_store`。
- `GET /api/v1/triage/tickets`：分页查询历史诊断工单，支持按 `keyword`（工单号/客户描述）与 `feedbackStatus`（`ACCURATE`/`INACCURATE`/`NONE`）筛选。

### 5.3 知识库管理（写操作需 `ADMIN` 权限）
- `GET /api/v1/kb/documents`：分页/分类查询知识库文档列表。
- `POST /api/v1/kb/documents`：新增或上传 `.md` 文档，自动按 Markdown 标题切片（每片约 500–800 字符，重叠 100 字符）并写入 `vector_store`。
- `DELETE /api/v1/kb/documents/{id}`：删除文档并按 `metadata.kb_doc_id` 级联清理 `vector_store` 中的对应向量。

---

## 6. AI 结构化输出 Schema 与 Prompt 规范

### 6.1 Java 结构化输出 DTO (`DiagnosisAiOutput.java`)
```java
public record DiagnosisAiOutput(
    RdBrief rdBrief,
    CustomerReply customerReply
) {
    public record RdBrief(
        String issueSummaryZh,          // 中文核心问题摘要
        String suspectedRootCauseZh,    // 疑似根因分析（中文）
        String severity,                // P0 | P1 | P2 | P3
        int confidenceScore,            // 0-100 置信度
        List<String> keyErrorEvidence,  // 关键报错行/堆栈摘录
        List<String> nextDebugCommands, // 建议执行的 curl / SQL / Linux 排查命令
        List<String> referencedKbTitles // 实际参考的知识库文档标题
    ) {}

    public record CustomerReply(
        String subjectEn,               // 英文邮件标题
        String emailBodyEn,             // 得体、专业的英文回复正文
        List<String> infoNeededFromCustomerEn // 需要客户补充的排查信息清单
    ) {}
}
```

### 6.2 System Prompt 核心约束 (`prompts/triage-system.st`)
- **角色设定**：资深出海 SaaS 技术支持专家（Staff TSE）与后端架构师。
- **防幻觉约束**：
  1. 严格基于提供的脱敏日志和知识库片段推理，**严禁编造日志中不存在的报错代码或 Request-ID**。
  2. 若日志信息不足以确认根因，必须如实降低 `confidenceScore`（< 60），并在 `infoNeededFromCustomerEn` 中列出需要客户补充的具体信息。
  3. `rdBrief` 字段必须使用**精准的中文技术术语**（便于直接贴进国内研发 Jira）；`customerReply` 字段严格遵循用户指定的 `replyLanguage`（`EN` 使用地道、礼貌、无中式英语腔的英文；`ZH` 使用礼貌、专业、清晰的简体中文）以及 `tone`（Formal / Apologetic / Concise）。

---

## 7. 前端页面与交互设计规范

1. **顶部导航栏**：
   - Logo (`TriageFlow AI`) + 页面切换（`Workspace` / `Knowledge Base` / `History`）
   - 右侧：`EN / 中文` 切换按钮（默认 `EN`）+ `Role Switcher`（当前角色胶囊标签，支持一键切换 `TSE` / `Admin`）。
2. **主工作台 (`WorkspaceView`) — 左右分栏布局**：
   - **左侧（输入区）**：
     - 顶部放置 **3 个一键填入演示场景按钮**（Webhook / 504 Timeout / iOS WebView），随当前界面语言自动展示中/英文标题与问题描述。
     - 客户问题描述输入框（支持中/英文）+ 日志输入区（支持粘贴文本或真实拖拽/点击上传 `.log` 文件）。
     - 回复语气选择器（`FORMAL` / `APOLOGETIC` / `CONCISE`）+ 回复语言选择器（`English` / `中文`）+ `Start Diagnosis` 主按钮（诊断中支持实时计时与一键取消）。
   - **右侧（实时诊断与双视角结果区）**：
     - 顶部：**4 步实时进度条（SSE Stepper）**，随界面语言显示中/英文进度文案、实时耗时与取消操作。
     - 卡片 1 — **内部研发简报 (R&D Brief)**：展示严重等级徽章、置信度进度条（`<60%` 黄色低置信度预警）、可展开的 **脱敏日志高亮预览**（高亮 `[REDACTED_*]` 标记）、中文根因分析、可一键复制的排查命令代码块、可点击查看原文的命中知识库引用卡片，右上角提供 **`Copy for Jira (Markdown)`** 按钮。
     - 卡片 2 — **客户回复草稿 (Customer Reply)**：展示客户邮件标题与正文，支持 **内联微调编辑**、**`Copy Email`**、**一键切换语气与回复语言（EN / 中文）重生成**，底部提供 `Accurate / Inaccurate` 反馈按钮与带 **审阅编辑弹窗** 的 `Promote to KB`（沉淀知识库）按钮。
3. **知识库管理 (`KbManageView`)**：
   - 支持所有角色点击标题或「查看」按钮在只读抽屉中查阅完整 RCA Markdown 正文；`ADMIN` 角色支持新建、上传 `.md` 文件、编辑、重向量化与级联删除。
4. **历史工单 (`HistoryView`)**：
   - 支持按工单号/关键词与反馈状态（`ACCURATE`/`INACCURATE`/`NONE`）筛选，完整保留脱敏摘要与待补充信息清单。

---

## 8. 单机 Docker Compose 与 Nginx 部署规范

### 8.1 Nginx SSE 关键配置 (`docker/nginx.conf`)
```nginx
location /api/v1/triage/analyze {
    proxy_pass http://backend:8080;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_buffering off;           # 关闭缓冲确保 SSE 实时推送
    proxy_cache off;
    proxy_read_timeout 120s;       # 防止 LLM 推理期间连接超时
    chunked_transfer_encoding on;
}
```

### 8.2 容器编排 (`docker/docker-compose.yml`)
- `postgres`: `pgvector/pgvector:pg16`，挂载 `init.sql` 自动初始化表结构与种子账号。
- `backend`: 基于 `eclipse-temurin:21-jre-alpine`，配置健康检查与 `depends_on: postgres`。
- `nginx`: 多阶段构建 Vue 3 静态产物并挂载 `nginx.conf`，仅对外暴露 `80/443` 端口。

---

## 9. 分阶段开发指令 (Agent Execution Milestones)

请 Coding Agent 严格按以下 5 个阶段依次推进，**每完成一个阶段必须通过本地自测验证后再进入下一阶段**：

- **Phase 1 — 骨架与数据库**：初始化 Monorepo 结构、生成 `.env.example` 与 `.gitignore`、配置 `docker-compose.yml`（先起 Postgres）、完成 `init.sql` 建表、跑通 Spring Boot + MyBatis-Plus + Spring AI (SiliconFlow) 连通性测试。
- **Phase 2 — 知识库与向量化**：实现 `kb_document` CRUD、Markdown 按标题切片、写入 `PgVectorStore`、相似度检索接口，并将 `knowledge-base/` 下 3 篇英文 RCA 种子文档在启动时自动导入。
- **Phase 3 — 日志管道与 SSE 诊断闭环**：实现 PII 正则脱敏 + 单元测试、日志降噪提取、SSE 4 步进度推送、Spring AI 结构化输出、`triage_ticket` 落库、Caffeine 限流与 3 个预设场景接口。
- **Phase 4 — 权限、语气重生成与知识库沉淀**：补全 JWT 登录与 `demo-switch` 接口、角色权限拦截、邮件语气重生成接口、反馈与 `promote-kb` 飞轮接口。
- **Phase 5 — 前端工作台与全栈打包**：开发 Vue 3 + TS + Tailwind + `vue-i18n` 前端全页面（含 SSE 进度条、双视角卡片、知识库管理、历史记录），完成全栈 `docker-compose up --build` 联调与全英文 `README.md` 编写。