---
name: tesla-fin-ai-deploy
description: >-
  Use this skill when the user asks to verify, build, containerize, troubleshoot,
  commit, or deploy the Tesla Financial AI (Spring Boot + Angular + pgvector)
  application locally, to GHCR, or to Render/Railway/PROD.
---

# Tesla Financial AI Deployment Skill

Follow the runbook and guardrails defined in:
- **Agent Specification:** [tesla-fin-ai-deployer-agent.md](../../../agent/tesla-fin-ai-deployer-agent.md)
- **Full Deployment Guide:** [DEPLOYMENT_GUIDE.md](../../../docs/DEPLOYMENT_GUIDE.md)

## Quick Checklist
1. Verify `.env` is excluded before any Git operations.
2. Validate backend (`docker compose build backend`) and frontend (`npm.cmd run build` + `npm.cmd test -- --watch=false --browsers=ChromeHeadless`).
3. Bring up the local stack with `docker compose up -d --wait` and check `http://localhost:4200/actuator/health`.
4. Commit and push via the `git` MCP server (`git_status` -> `git_add` -> `git_commit` -> `git_push`) to trigger GHCR CI/CD.
