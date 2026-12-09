# Deployment Guide & File-by-File Architecture (`tesla-fin-ai`)

This guide explains **every deployment file** in `tesla-fin-ai`, **why** each file exists, and the **step-by-step instructions** to run or deploy the application locally, via GitHub Container Registry (`ghcr.io`), on a PROD Linux VM, or via PaaS (Render / Railway).

---

## 1. Deployment Architecture Overview

```mermaid
flowchart LR
    Dev["Developer / git push main"] --> GHA["GitHub Actions (.github/workflows/ci.yml)"]
    GHA -->|"Runs mvn test + ng build"| Verify["Automated CI Checks"]
    Verify -->|"Push to main"| GHCR["GitHub Container Registry (ghcr.io)"]

    GHCR -->|"Pull pre-built images"| ProdVM["PROD VM (docker-compose.prod.yml)"]
    Dev -->|"Connect repo"| Render["Render Blueprint (render.yaml)"]
    Dev -->|"Local build"| LocalDocker["Local Docker (docker-compose.yml)"]

    subgraph Runtime["Running 3-Tier Stack"]
        FE["Frontend Container (Nginx + Angular 19)<br/>nginx.conf.template -> BACKEND_URL"] -->|/api, /sse, /mcp| BE["Backend Container (Spring Boot 3.4 + Java 21)"]
        BE -->|JDBC + Flyway + pgvector| DB[("PostgreSQL 16 + pgvector")]
    end
```

---

## 2. Why Each Deployment File Was Created

| File | Purpose & Why It Was Created |
| :--- | :--- |
| [`.gitignore`](../.gitignore) | Prevents generated build outputs (`backend/target/`, `frontend/dist/`, `frontend/node_modules/`, `frontend/.angular/`) and local secrets (`.env`) from being committed to Git. |
| [`.env.example`](../.env.example) | Documents all required environment variables (`DB_*`, `LLM_*`, `SEC_USER_AGENT`) safely without exposing real credentials. Copied to `.env` before running. |
| [`backend/Dockerfile`](../backend/Dockerfile) | **Multi-stage build** (`maven:3.9.9-eclipse-temurin-21` -> `eclipse-temurin:21-jre-alpine`). Compiles Java 21, runs `mvn test`, packages the Spring Boot fat JAR, and runs it as a non-root `appuser` with container-aware JVM memory flags (`-XX:MaxRAMPercentage=75.0`). |
| [`backend/.dockerignore`](../backend/.dockerignore) | Excludes `backend/target/` from the Docker build context so image builds stay fast and clean. |
| [`frontend/Dockerfile`](../frontend/Dockerfile) | **Multi-stage build** (`node:22-alpine` -> `nginx:alpine`). Installs exact locked npm dependencies (`npm ci`), builds the Angular 19 production bundle, and serves static assets via Nginx. Includes a startup wrapper ensuring `BACKEND_URL` always has `http://` or `https://` for PaaS compatibility. |
| [`frontend/.dockerignore`](../frontend/.dockerignore) | Excludes `frontend/node_modules/`, `dist/`, and `.angular/` from the Docker build context (reducing context transfer from >150 MB to <1 MB). |
| [`frontend/nginx.conf.template`](../frontend/nginx.conf.template) | Configures Nginx to serve the Angular SPA (`try_files $uri $uri/ /index.html`) AND reverse-proxy `/api/`, `/actuator/`, `/sse`, and `/mcp/` to `${BACKEND_URL}`. Eliminates CORS issues and works across Docker Compose (`http://backend:8080`), Render, and Railway without editing code. |
| [`docker-compose.yml`](../docker-compose.yml) | **Local / All-in-One Build Stack.** Builds `backend` and `frontend` from source, starts `pgvector/pgvector:pg16` on host port `5433` (avoiding collisions with any local PostgreSQL on `5432`), enforces startup healthchecks, and defaults `LLM_API_KEY` to `demo-key-not-configured` so the app boots cleanly even before an LLM key is added. |
| [`docker-compose.prod.yml`](../docker-compose.prod.yml) | **Production Pull-Only Stack.** Uses pre-built `ghcr.io/subir-sharma26/tesla-fin-ai-backend:latest` and `tesla-fin-ai-frontend:latest` images so a PROD server deploys in seconds without compiling Java or Angular. Requires explicit `DB_PASSWORD` in `.env`. |
| [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) | **CI & CD Pipeline.** Runs `mvn -B test` and `npm ci && npm run build` on every pull request and push. On pushes to `main`, automatically builds and pushes versioned Docker images (`latest` and commit SHA) to GitHub Container Registry (`ghcr.io`). |
| [`render.yaml`](../render.yaml) | **Render Blueprint (Infrastructure-as-Code).** Lets you connect the GitHub repo in Render once and provision PostgreSQL (`tesla-fin-db`), Spring Boot (`tesla-fin-backend`), and Angular/Nginx (`tesla-fin-frontend`) automatically with environment variables and `/actuator/health` probes wired. |

---

## 3. Step-by-Step Deployment Instructions

### Target A: Local Docker Stack (Build & Run on Your Machine)
1. **Start Docker Desktop** and verify `docker info` succeeds.
2. **Create `.env`** from the template (optional if testing in Deterministic-Only Mode):
   ```powershell
   cd C:\Users\Personal\projects\tesla-fin-ai
   copy .env.example .env
   ```
   Edit `.env` to add your `LLM_API_KEY` and `SEC_USER_AGENT` (`TeslaFinAI/1.0 (your-email@example.com)`).
3. **Build and start all 3 containers:**
   ```powershell
   docker compose up --build -d --wait
   ```
4. **Verify health & sync data:**
   - Open `http://localhost:4200` (UI), `http://localhost:4200/actuator/health` (`{"status":"UP"}`), and `http://localhost:8080/swagger-ui.html`.
   - Click **Sync SEC EDGAR Data** in the top banner to ingest Tesla's official SEC filings into PostgreSQL (and `pgvector` if `LLM_API_KEY` is set).

---

### Target B: Automated CI/CD via GitHub Actions -> GHCR (`ghcr.io`)
1. **Commit and push** changes to `main` on `https://github.com/subir-sharma26/subirs-creations`:
   ```powershell
   git add .
   git commit -m "chore: update app"
   git push origin main
   ```
2. Open the **Actions** tab on GitHub and confirm the **CI & CD Pipeline** workflow completes:
   - `backend` job passes `mvn -B test`
   - `frontend` job passes `npm ci && npm run build`
   - `publish-ghcr` job pushes `ghcr.io/subir-sharma26/tesla-fin-ai-backend:latest` and `ghcr.io/subir-sharma26/tesla-fin-ai-frontend:latest`.
3. *(First-time visibility check)* In GitHub -> **Packages**, set package visibility to **Public** (or log in on your server with `docker login ghcr.io` using a PAT with `read:packages`).

---

### Target C: Production Linux VM (AWS EC2 / Azure VM / DigitalOcean / GCP)
1. Provision an Ubuntu VM with Docker & Docker Compose plugin installed.
2. Clone the repository and configure production secrets:
   ```bash
   git clone https://github.com/subir-sharma26/subirs-creations.git
   cd subirs-creations
   cp .env.example .env
   # Edit .env: set a strong DB_PASSWORD, real LLM_API_KEY, and SEC_USER_AGENT
   ```
3. Pull pre-built images from `ghcr.io` and start the stack:
   ```bash
   docker compose -f docker-compose.prod.yml pull
   docker compose -f docker-compose.prod.yml up -d --wait
   ```
4. Verify containers and place a TLS reverse proxy (Caddy or Nginx + Let's Encrypt) in front of port `80` (or `FRONTEND_PORT`).

---

### Target D: PaaS Auto-Deploy from GitHub (Render or Railway)

#### Option D1: Render (`render.yaml`)
1. Log in to **Render** -> **New +** -> **Blueprint**.
2. Connect `subir-sharma26/subirs-creations` (`main` branch).
3. Render reads `render.yaml` and prompts for `LLM_API_KEY`.
4. Ensure your selected PostgreSQL plan supports the `pgvector` (`vector`) extension so Flyway migration `V1__init_financial_schema.sql` (`CREATE EXTENSION IF NOT EXISTS vector;`) succeeds.
5. Once live, open the `tesla-fin-frontend` URL and click **Sync SEC EDGAR Data**.

#### Option D2: Railway
1. Create a new Railway project from GitHub repo `subir-sharma26/subirs-creations`.
2. Add a **pgvector** PostgreSQL database service (`pgvector/pgvector:pg16`).
3. Add **Service 1 (`backend`)** pointing to `backend/Dockerfile` with variables:
   - `SPRING_PROFILES_ACTIVE=prod`
   - `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` (linked from Postgres service)
   - `LLM_API_KEY`, `LLM_BASE_URL`, `LLM_MODEL`, `LLM_EMBEDDING_MODEL`, `SEC_USER_AGENT`
4. Add **Service 2 (`frontend`)** pointing to `frontend/Dockerfile` with:
   - `BACKEND_URL=http://${{backend.RAILWAY_PRIVATE_DOMAIN}}:8080`

---

### Target E: Local IDE / Terminal Development (Without Full Docker)
1. Start only the database container: `docker compose up -d db` (exposes `pgvector` on `localhost:5433`).
2. Set environment variables (`DB_PORT=5433`, `DB_HOST=localhost`, `DB_NAME=tesla_fin_ai`, `DB_USER=postgres`, `DB_PASSWORD=postgres`, `LLM_API_KEY`, `SEC_USER_AGENT`) in PowerShell or IntelliJ IDEA Run Configuration.
3. Run backend (`mvn spring-boot:run` or `TeslaFinAiApplication` in IntelliJ IDEA) and frontend (`cd frontend && npm.cmd start` -> `http://localhost:4200`).
