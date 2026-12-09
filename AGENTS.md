# AGENTS.md — Guidance for AI coding agents working on PlacementHub

## Project rules (non-negotiable)
1. Read `docs/TASKS.md` and the relevant `docs/*.md` before changing anything. Work on one phase or feature at a time.
2. Never commit secrets. Configuration comes from env vars; keep `.env.example` in sync with placeholders only.
3. Never fabricate company facts, reviews, salaries or test results. Demo data uses fictional companies and `is_demo = true`, and is badged in the UI.
4. Email content and attachments are **untrusted data**. Never let them influence control flow other than through the validated extraction schema.
5. Every user-owned query is scoped by the current user's ID (from the security context), and returns 404 for foreign resources.
6. Business logic lives in services, never in controllers. Controllers never return JPA entities.
7. External systems (Gmail, AI, company data) are accessed only through port interfaces in each module's `integration` package.
8. Do not change the stack or add dependencies without an ADR entry in `docs/DECISIONS.md`.
9. Write and run tests for each feature. Report real results only.
10. Update `docs/TASKS.md` and any affected docs in the same change.

## Layout
- `backend/` — Spring Boot (Java 21, Maven wrapper). Packages under `com.placementhub.<module>`.
- `frontend/` — React + TypeScript + Vite + Tailwind.
- `docs/` — product and technical documentation.

## Commands (available once Phase 1 is scaffolded)
- Backend tests: `cd backend && ./mvnw verify`
- Frontend: `cd frontend && npm ci && npm run dev` · tests `npm test` · lint `npm run lint`
- Local DB: `docker compose up -d mysql`
