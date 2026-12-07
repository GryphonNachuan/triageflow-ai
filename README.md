# TriageFlow AI

**AI-Powered Ticket Triage & Log Diagnostics Workbench** for global B2B SaaS and technical support engineering (TSE) teams.

TriageFlow AI bridges the gap between **English-speaking overseas customers** and **Chinese-speaking R&D teams** by combining automated PII redaction, log noise reduction, PostgreSQL `pgvector` RAG retrieval, and structured dual-perspective AI generation in a single real-time SSE workflow.

---

## Architecture

```mermaid
flowchart LR
    U[Browser / Vue 3 + TS] -->|HTTP & SSE| N[Nginx Reverse Proxy]
    N -->|proxy_buffering off| B[Spring Boot 3.4 + Java 21]
    subgraph Pipeline [4-Step Triage Pipeline]
        P1[1. PII Masking] --> P2[2. Log Denoising]
        P2 --> P3[3. pgvector RAG]
        P3 --> P4[4. Dual-Perspective LLM]
    end
    B --> Pipeline
    B <-->|MyBatis-Plus + PgVectorStore| DB[(PostgreSQL 16 + pgvector)]
    B <-->|Spring AI OpenAI-Compatible| AI[SiliconFlow: DeepSeek-V3.2 & BAAI/bge-m3]
```

---

## Key Features

- **4-Step Real-Time SSE Diagnosis Pipeline**:
  1. **PII Redaction & Transparent Preview**: Line-streaming regex masking for IPv4 addresses, emails, JWTs, Bearer/API keys, credentials, and phone numbers — zero raw PII is ever sent to LLMs or stored in PostgreSQL, with a collapsible `[REDACTED_*]` highlighted log preview in the UI.
  2. **Log Denoising & Metadata Extraction**: Filters verbose `DEBUG`/`INFO` noise while retaining `ERROR`/`WARN`/`Exception`/`4xx`/`5xx` lines (`±3` lines context), extracts `Request-ID`/`Trace-ID`, deduplicates frames, and caps summaries at 6,000 characters. Supports real drag-and-drop `.log` uploads, live elapsed timer, and diagnosis cancellation.
  3. **RAG Knowledge Base Lookup**: Heading-aware Markdown chunking indexed into PostgreSQL `pgvector` (`1024`-dim `BAAI/bge-m3` with HNSW cosine index), with clickable KB reference previews and `.md` file upload for Admins.
  4. **Dual-Perspective Structured Output**: Simultaneously produces a **Chinese R&D Escalation Brief** (Jira-ready Markdown, severity `P0`–`P3`, confidence score with `<60%` warning, debug commands) and an inline-editable **Bilingual Customer Reply Draft (`EN` / `中文`)** with one-click tone (`FORMAL` / `APOLOGETIC` / `CONCISE`) and language switching.
- **Knowledge Base Flywheel (Review-Before-Index)**: Mark tickets as `ACCURATE` / `INACCURATE`, filter history by keyword or feedback status, and promote resolved tickets via an editable RCA Markdown preview modal before indexing into `vector_store`.
- **Guest-Friendly + JWT RBAC**: Visitors can test all 3 built-in bilingual demo presets immediately without registering, and use the top-bar **Demo Role Switcher (`TSE` ⇄ `Admin`)** to verify role-based access control on Knowledge Base mutations.
- **Cost & Abuse Protection**: Dual-layer Caffeine rate limiting (per-IP hourly quota + global daily circuit breaker) with graceful fallback.
- **Bilingual UI (`EN / 中文`)**: Built with Vue 3, TypeScript, Tailwind CSS, Element Plus, and `vue-i18n` (default `en-US`).

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Frontend** | Vue 3 (Composition API), TypeScript, Vite, Tailwind CSS, Element Plus, Pinia, `vue-i18n`, `@microsoft/fetch-event-source` |
| **Backend** | Java 21, Spring Boot `3.4.5`, Spring Security (JWT), MyBatis-Plus `3.5.18`, Caffeine |
| **AI Orchestration** | Spring AI `1.1.8` (`spring-ai-starter-model-openai`, `spring-ai-starter-vector-store-pgvector`) |
| **Models** | SiliconFlow — Chat: `deepseek-ai/DeepSeek-V3.2`, Embedding: `BAAI/bge-m3` (1024 dims) |
| **Database** | PostgreSQL 16 + `pgvector` (HNSW cosine index) |
| **Deployment** | Docker Compose (`pgvector/pgvector:pg16`, `eclipse-temurin:21-jre-alpine`, `nginx:1.27-alpine`) |

---

## Quick Start

### 1. Configure Environment Variables

```bash
cp .env.example .env
# Edit .env and set your SILICONFLOW_API_KEY
```

> Never commit `.env` to version control.

### 2. Full-Stack Launch (Docker Compose)

```bash
docker compose --env-file .env -f docker/docker-compose.yml --profile full up -d --build
```

Open **http://localhost** in your browser. On first boot, 3 English RCA seed documents from `knowledge-base/` are automatically chunked and indexed into `pgvector`.

### 3. Local Development Mode

```bash
# 1) Start PostgreSQL + pgvector only
docker compose --env-file .env -f docker/docker-compose.yml up -d postgres

# 2) Run Spring Boot backend (port 8080)
cd backend && mvn spring-boot:run

# 3) Run Vite dev server (port 5173, proxies /api -> localhost:8080)
cd frontend && npm install && npm run dev
```

---

## Core API Endpoints

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/health`, `/api/v1/health/ai` | Public | DB (`pgvector`) & SiliconFlow AI connectivity check |
| `POST` | `/api/v1/auth/login`, `/demo-switch` | Public | JWT login & instant `TSE`/`ADMIN` role switcher |
| `GET` | `/api/v1/triage/presets` | Public | 3 built-in bilingual (`EN` / `ZH`) demo triage scenarios |
| `POST` | `/api/v1/triage/analyze` | Public | `multipart/form-data` (`replyLanguage: EN\|ZH`) → `text/event-stream` 4-step SSE diagnosis |
| `POST` | `/api/v1/triage/tickets/{id}/regenerate-email` | Public | Rewrite customer email by `tone` (`FORMAL` / `APOLOGETIC` / `CONCISE`) & `language` (`EN` / `ZH`) |
| `POST` | `/api/v1/triage/tickets/{id}/feedback` | Public | Submit `ACCURATE` / `INACCURATE` feedback |
| `POST` | `/api/v1/triage/tickets/{id}/promote-kb` | `ADMIN` | Convert resolved ticket into RCA Markdown & index into `pgvector` |
| `GET` | `/api/v1/kb/documents`, `/api/v1/kb/search` | Public | List RCA articles & semantic vector search |
| `POST/PUT/DELETE` | `/api/v1/kb/documents/**` | `ADMIN` | Manage RCA articles with automatic cascading vector cleanup |

---

## License

MIT
