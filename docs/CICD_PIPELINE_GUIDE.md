# CI/CD Pipeline Guide (`tesla-fin-ai`)

> **Interactive n8n-Style Visual Workflow:** Open [`docs/cicd-n8n-flow.html`](./cicd-n8n-flow.html) in any browser to inspect every node, Bezier flow wire, secret, and simulate a live CI/CD run step-by-step.

---

## 1. End-to-End CI/CD Flow

```mermaid
flowchart LR
    Trigger["Trigger<br/>git push main / PR / manual"] --> BE["CI Job 1: Backend<br/>Java 21 + mvn -B test"]
    Trigger --> FE["CI Job 2: Frontend<br/>Node 22 + ng build + ng test"]
    BE --> Gate{"Branch == main?"}
    FE --> Gate
    Gate -->|Pull Request| DonePR["PR Checks Passed (No Push)"]
    Gate -->|Push to main| GHCR["CD Job 3: publish-ghcr<br/>Buildx + Push Backend & Frontend Images"]
    GHCR --> Deploy["CD Job 4: deploy-prod<br/>Trigger Render Deploy Hook / Pull on VM"]
```

---

## 2. Step-by-Step Breakdown of Every CI/CD Stage

### Stage 1: Trigger (`on: push / pull_request / workflow_dispatch`)
- **Defined in:** [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)
- **What happens:**
  - **Pull Requests to `main`:** Runs CI verification (`backend` and `frontend` jobs) without publishing Docker images.
  - **Pushes to `main` (or manual `workflow_dispatch`):** Runs CI verification AND proceeds to CD image publishing and deployment.

### Stage 2A: Backend CI (`backend` job)
- **Runner:** `ubuntu-latest` with Eclipse Temurin **Java 21** + Maven dependency cache.
- **Command:** `mvn -B test` inside `backend/`.
- **What it verifies:**
  - `FinancialCalculationServiceTest` (exact `BigDecimal` YoY `+`/`-` % and `+10%` EBIT/EBITDA projections)
  - `SecXbrlParserTest` (SEC EDGAR XBRL parsing and derived `EBITDA` / `FREE_CASH_FLOW`)
  - `ChatControllerTest` (`@WebMvcTest` JSON envelope & input validation)

### Stage 2B: Frontend CI (`frontend` job — runs in parallel with Backend)
- **Runner:** `ubuntu-latest` with **Node 22** + npm lockfile cache (`frontend/package-lock.json`).
- **Commands:**
  1. `npm ci` (clean deterministic install from lockfile)
  2. `npm run build` (`ng build` strict TypeScript + production bundle)
  3. `npx ng test --watch=false --browsers=ChromeHeadless` (runs Jasmine specs in headless Chrome)

### Stage 3: Container Build & Registry Push (`publish-ghcr` job)
- **Condition:** Only runs on `push` to `refs/heads/main` after **both** `backend` and `frontend` pass.
- **Authentication:** Uses automatic `${{ secrets.GITHUB_TOKEN }}` (`permissions: packages: write`) to log in to `ghcr.io`.
- **Actions:**
  1. Sets up Docker Buildx (`docker/setup-buildx-action@v3`) with GitHub Actions layer caching (`type=gha`).
  2. Builds `backend/Dockerfile` and pushes:
     - `ghcr.io/subir-sharma26/tesla-fin-ai-backend:latest`
     - `ghcr.io/subir-sharma26/tesla-fin-ai-backend:<commit-sha>`
  3. Builds `frontend/Dockerfile` and pushes:
     - `ghcr.io/subir-sharma26/tesla-fin-ai-frontend:latest`
     - `ghcr.io/subir-sharma26/tesla-fin-ai-frontend:<commit-sha>`

### Stage 4: Production Deployment (`deploy-prod` job)
- **Condition:** Runs after `publish-ghcr` succeeds on `main`.
- **How it deploys:**
  - **Option A — Render Auto-Deploy Webhook:** Add a repository secret named `RENDER_DEPLOY_HOOK_URL` in GitHub (**Settings -> Secrets and variables -> Actions**). `deploy-prod` calls `curl -fsSL -X POST "$RENDER_HOOK"` to roll out the new version.
  - **Option B — PROD VM Pull (`docker-compose.prod.yml`):** If `RENDER_DEPLOY_HOOK_URL` is not set, `deploy-prod` finishes cleanly after logging that GHCR images are published and ready to pull on your VM:
    ```bash
    docker compose -f docker-compose.prod.yml pull
    docker compose -f docker-compose.prod.yml up -d --wait
    ```

---

## 3. One-Time GitHub Setup Checklist

1. **GitHub Actions Permissions:** In your repository **Settings -> Actions -> General -> Workflow permissions**, ensure **Read and write permissions** is enabled (already requested by `packages: write` in `ci.yml`).
2. **Optional Render Deploy Hook Secret:** Copy your Render Deploy Hook URL into GitHub **Settings -> Secrets and variables -> Actions -> New repository secret -> `RENDER_DEPLOY_HOOK_URL`**.
3. **Rollback Strategy:** Every image is tagged with its exact Git commit SHA (`:<github.sha>`). To roll back on PROD, pin that SHA tag in `docker-compose.prod.yml` and run `docker compose -f docker-compose.prod.yml up -d`.
