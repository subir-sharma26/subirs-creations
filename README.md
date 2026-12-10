# Tesla Financial AI (`tesla-fin-ai`)

A production-ready **AI Financial Intelligence Platform** for **Tesla, Inc. (`TSLA`, SEC CIK `0001318605`)** built with **Angular 19**, **Java 21 / Spring Boot 3.4**, **Spring AI**, **MCP Server**, and **PostgreSQL + pgvector**.

## Why Hybrid RAG + Deterministic Math?

LLMs are great at reading 10-K narratives and explaining trends, **but they should never do raw financial math**. This project separates responsibilities cleanly:

```text
[SEC EDGAR API]
   ├──► XBRL Facts (JSON) ──► PostgreSQL (financial_metrics) ──► Deterministic Java Math (YoY %, EBIT, EBITDA)
   └──► 10-K/10-Q Text     ──► pgvector (embeddings)          ──► RAG Narrative Citations
                                                                          │
                          Spring AI ChatClient + MCP Server (@Tool) ◄─────┘
                                                │
                                                ▼
                      Angular UI (Chat + Tables + What-If Simulator + Pipeline Diagram)
```

## Key Features
- **Live SEC EDGAR Sync**: Fetches official Tesla 10-K/10-Q XBRL facts and filing narratives (rate-limited & compliant with SEC `User-Agent` policy).
- **Zero-Hallucination Financial Chat**: Spring AI invokes deterministic Java `@Tool` methods against PostgreSQL for numbers and `pgvector` for qualitative context.
- **YoY Comparison Tables**: Automatically fetches prior-year data and calculates signed percentage growth (`+X.XX%` / `-Y.YY%`) across both years.
- **What-If Growth Simulator**: Enter Year `+1` and Year `+2` growth percentages (e.g., `10%`) to simulate **Revenue, Gross Profit, EBIT, D&A, EBITDA, and Net Income** in tables and ECharts diagrams.
- **Live AI Pipeline Inspector**: Visual architecture & trace diagram in the UI showing every tool call, DB query, and RAG retrieval step for each question.
- **Built-in MCP Server (`/sse`)**: Exposes Tesla's deterministic financial tools (`compareMetricYearOverYear`, `simulateGrowthForecast`, `getAnnualFinancialMetrics`, `searchSecFilingNarratives`) via Spring AI MCP Server (`spring-ai-starter-mcp-server-webmvc`) so external MCP clients (Antigravity, Claude Desktop, Cursor) can query verified Tesla data directly.
- **PROD-Ready Container Stack**: Multi-stage Docker builds, non-root Spring Boot runtime, Nginx reverse proxy (`/api/`, `/sse`, `/mcp/`), Flyway DB migrations, and Actuator health checks.

---

## Option 0: Launch Directly Inside GitHub (GitHub Codespaces)

1. Open `https://github.com/subir-sharma26/subirs-creations`.
2. Click **Code -> Codespaces -> Create codespace on main**.
3. GitHub automatically provisions Docker (`.devcontainer/devcontainer.json`), runs `docker compose up --build -d --wait`, and forwards port **4200** (`https://<codespace>-4200.app.github.dev`) so you can use the live Angular UI + Spring Boot + PostgreSQL app right in your browser.

---

## Option 1: Quick Start with Docker Compose (Local Build)

1. Copy `.env.example` to `.env` and set your `LLM_API_KEY` and `SEC_USER_AGENT`:
   ```bash
   cp .env.example .env
   ```
2. Start PostgreSQL + pgvector, Spring Boot backend, and Angular + Nginx frontend:
   ```bash
   docker compose up --build -d
   ```
3. Open:
   - **Angular UI**: `http://localhost:4200`
   - **Swagger API Docs**: `http://localhost:8080/swagger-ui.html`
   - **Health Check**: `http://localhost:8080/actuator/health`
   - **MCP SSE Endpoint**: `http://localhost:8080/sse` (or `http://localhost:4200/sse` through Nginx)
4. Click **"Sync SEC EDGAR Data"** in the top banner to ingest Tesla's official filings.

---

## Option 1B: Deploy to PROD Using Pre-Built GHCR Images (GitHub Actions CD)

Every push to `main` triggers [ci.yml](.github/workflows/ci.yml), which runs backend/frontend checks and publishes Docker images to **GitHub Container Registry (`ghcr.io`)**:
- `ghcr.io/subir-sharma26/tesla-fin-ai-backend:latest`
- `ghcr.io/subir-sharma26/tesla-fin-ai-frontend:latest`

On any Linux PROD VM with Docker:
```bash
git clone https://github.com/subir-sharma26/subirs-creations.git
cd subirs-creations
cp .env.example .env   # set a strong DB_PASSWORD, LLM_API_KEY, SEC_USER_AGENT
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
```

---

## Option 1C: Auto-Deploy from GitHub on Render / Railway (PaaS)

- **Render Blueprint:** Connect `subir-sharma26/subirs-creations` in Render -> **New Blueprint Instance** -> Render reads `render.yaml` (`tesla-fin-db`, `tesla-fin-backend`, `tesla-fin-frontend`). Ensure `pgvector` extension (`vector`) is supported on your selected Render Postgres plan.
- **Railway:** Create a project from `subir-sharma26/subirs-creations`, add the `pgvector/pgvector:pg16` database template, deploy `backend/Dockerfile` (`SPRING_PROFILES_ACTIVE=prod`, `DB_*`, `LLM_API_KEY`, `SEC_USER_AGENT`), and deploy `frontend/Dockerfile` with `BACKEND_URL=http://${{tesla-fin-backend.RAILWAY_PRIVATE_DOMAIN}}:8080`.

---

## Option 2: Set Up & Run Locally Using Local Environment Variables (IntelliJ + Terminal)

### Prerequisites
- **Java 21 (JDK 21)** & **Maven 3.9+** (or open `backend/pom.xml` in **IntelliJ IDEA**)
- **Node.js 22+** & **npm**
- **PostgreSQL 16 with `pgvector` extension** (you can either install Postgres+pgvector locally or start just the database container with `docker compose up -d db`)

### Step 1: Start PostgreSQL + pgvector
If using Docker just for the database (`docker compose up -d db` exposes pgvector on host port `5433` so it won't conflict with a local Postgres on `5432`):
```powershell
docker compose up -d db
$env:DB_PORT="5433"
```
*(Or if using your own local PostgreSQL on `5432`, set `$env:DB_PORT="5432"` and ensure `CREATE EXTENSION IF NOT EXISTS vector;` is enabled in database `tesla_fin_ai`.)*

### Step 2: Set Local Environment Variables

#### Windows PowerShell
```powershell
$env:DB_HOST="localhost"
$env:DB_PORT="5432"
$env:DB_NAME="tesla_fin_ai"
$env:DB_USER="postgres"
$env:DB_PASSWORD="postgres"

# OpenAI-compatible LLM settings (leave LLM_API_KEY empty to test in Deterministic-Only Mode)
$env:LLM_API_KEY="your-api-key-here"
$env:LLM_BASE_URL="https://api.openai.com"
$env:LLM_MODEL="gpt-4o-mini"
$env:LLM_EMBEDDING_MODEL="text-embedding-3-small"

# Required by SEC EDGAR fair-access policy
$env:SEC_USER_AGENT="TeslaFinAI/1.0 (your-email@example.com)"
```

#### macOS / Linux (`bash` / `zsh`)
```bash
export DB_HOST=localhost
export DB_PORT=5432
export DB_NAME=tesla_fin_ai
export DB_USER=postgres
export DB_PASSWORD=postgres

export LLM_API_KEY=your-api-key-here
export LLM_BASE_URL=https://api.openai.com
export LLM_MODEL=gpt-4o-mini
export LLM_EMBEDDING_MODEL=text-embedding-3-small

export SEC_USER_AGENT="TeslaFinAI/1.0 (your-email@example.com)"
```

> **Tip for IntelliJ IDEA:** Open `C:\Users\Personal\projects\tesla-fin-ai\backend\pom.xml` as a Maven project, edit the Run Configuration for `TeslaFinAiApplication`, and paste the variables above into **Environment variables** (semicolon-separated: `DB_HOST=localhost;DB_PORT=5432;DB_NAME=tesla_fin_ai;DB_USER=postgres;DB_PASSWORD=postgres;LLM_API_KEY=...;SEC_USER_AGENT=TeslaFinAI/1.0 (you@example.com)`).

### Step 3: Run the Spring Boot Backend Locally
From `backend/` (with the environment variables above set in the same shell), or click **Run** on `TeslaFinAiApplication` in IntelliJ:
```powershell
cd backend
mvn spring-boot:run
```
Backend will start on `http://localhost:8080` and automatically run Flyway migrations (`V1__init_financial_schema.sql`).

### Step 4: Run the Angular Frontend Locally
In a separate terminal from `frontend/`:
```powershell
cd frontend
npm.cmd install
npm.cmd start
```
*(Note: On Windows PowerShell, `npm.cmd` avoids script execution policy blocks on `npm.ps1`.)*

Open `http://localhost:4200`. Angular's dev proxy (`proxy.conf.json`) automatically forwards `/api/*` requests to `http://localhost:8080`.

### Step 5: Connect an External MCP Client (Optional)
Once the backend is running, external MCP clients (Antigravity, Claude Desktop, Cursor) can connect to the Spring AI MCP Server via SSE:
```json
{
  "mcpServers": {
    "tesla-fin-ai": {
      "url": "http://localhost:8080/sse"
    }
  }
}
```

---

## How to Verify the App Is Running & Live URLs

| Service / Check | URL / Command | Expected Result |
| :--- | :--- | :--- |
| **Angular UI** | `http://localhost:4200` | Dashboard loads (`HTTP 200`) with Statements, What-If Simulator, Chat, and Pipeline Diagram tabs |
| **Health & DB Probe** | `http://localhost:4200/actuator/health` | JSON with `"status":"UP"` and `"db":{"status":"UP"}` |
| **Sync & LLM Status** | `http://localhost:4200/api/v1/ingest/status` | Shows `llmConfigured` (`true`/`false`) and `latestAudit` |
| **Swagger API Docs** | `http://localhost:8080/swagger-ui.html` | Interactive OpenAPI documentation (`HTTP 200`) |
| **MCP Server (SSE)** | `http://localhost:8080/sse` (or `http://localhost:4200/sse`) | SSE endpoint exposing the 4 Tesla financial `@Tool` methods |
| **Container Status** | `docker compose ps` | `tesla-fin-db` and `tesla-fin-backend` show `(healthy)`, `tesla-fin-frontend` shows `Up` |
| **Container Logs** | `docker compose logs -f backend frontend` | Clean startup logs with no connection errors |

---

## Architecture, CI/CD & Deployment Docs
- [Illustrated CI/CD & Deployment Handbook (HTML Book)](docs/cicd-deployment-handbook.html)
- [n8n-Style Interactive CI/CD Flow (HTML)](docs/cicd-n8n-flow.html)
- [Hybrid RAG & MCP Architecture Diagram (HTML)](docs/rag-mcp-architecture.html)
- [Deployment Guide (Markdown)](docs/DEPLOYMENT_GUIDE.md)
- [CI/CD Pipeline Guide (Markdown)](docs/CICD_PIPELINE_GUIDE.md)
- [Deployment Agent Spec](agent/tesla-fin-ai-deployer-agent.md)

