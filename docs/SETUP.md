# PlacementHub — Local Setup

> Last updated: 2026-12-09 · Covers MySQL, the backend and the frontend.

## Prerequisites
| Tool | Version | Notes |
|---|---|---|
| JDK | **21 LTS** (Temurin recommended) | JDK 24 also builds (compiles with `--release 21`), but 21 is the target |
| Docker Desktop | current | Runs MySQL locally and the integration tests (Testcontainers) |
| Node.js | 22 LTS (≥ 22.12) | Frontend (Vite 8) |
| Maven | — | **Not needed**: use the wrapper `./mvnw` (`mvnw.cmd` on Windows) |

## 1. Configure environment
```powershell
Copy-Item .env.example .env
```
Edit `.env` and set at least `DB_PASSWORD` and `DB_ROOT_PASSWORD`. `.env` is git-ignored, so never commit it.

## 2. Start MySQL
> Docker Desktop is installed per-user here (`%LOCALAPPDATA%\Programs\DockerDesktop`). If `docker` is "not recognized", open a **new** terminal after Docker Desktop has started, or sign out and back in so the PATH updates. The tests don't need the `docker` command because Testcontainers talks to the engine directly.

```powershell
docker compose up -d mysql
```
MySQL 8.4 listens on `127.0.0.1:3306` (localhost only). Data persists in the `mysql-data` volume.

> **Port 3306 already taken?** (for example by a MySQL you installed on Windows) — set `DB_PORT=3307` in `.env`. Both `docker-compose.yml` and the backend read it, so nothing else changes.

## 3. Run the backend
```powershell
cd backend; .\mvnw.cmd spring-boot:run
```
- The `dev` profile is the default. It reads `../.env`, enables Swagger UI at http://localhost:8080/swagger-ui.html, and uses non-Secure cookies because it runs on plain http.
- Flyway applies `src/main/resources/db/migration` on start-up. Hibernate then **validates** the schema and never changes it.
- Health check: http://localhost:8080/actuator/health

## 4. Run the frontend
```powershell
cd frontend; npm ci; npm run dev
```
Open http://localhost:5173. Vite proxies `/api` and `/actuator` to the backend (`BACKEND_URL`, default `http://localhost:8080`), so the browser sees **one origin**: cookies stay `SameSite=Lax` and no CORS setup is needed.

| Command (in `frontend/`) | What it does |
|---|---|
| `npm run dev` | Dev server with hot reload on port 5173 |
| `npm test` | Vitest unit/component tests (no backend needed) |
| `npm run lint` | ESLint (includes the `dangerouslySetInnerHTML` ban) |
| `npm run typecheck` | TypeScript only |
| `npm run build` | Typecheck + production build to `dist/` |

## 5. Try the auth API by hand
The API needs the CSRF cookie and header (see docs/SECURITY.md §4). With curl:
```bash
curl -c jar -b jar http://localhost:8080/api/v1/auth/csrf
TOKEN=$(grep XSRF-TOKEN jar | awk '{print $7}')
curl -c jar -b jar -H "X-XSRF-TOKEN: $TOKEN" -H "Content-Type: application/json" \
  -d '{"fullName":"Test Student","email":"test@example.edu","password":"correct horse battery"}' \
  http://localhost:8080/api/v1/auth/register
curl -b jar http://localhost:8080/api/v1/auth/me
```

## Troubleshooting
| Symptom | Fix |
|---|---|
| `Communications link failure` on start-up | MySQL isn't running: `docker compose ps`, then wait for "healthy" |
| 403 on every POST | Missing or stale CSRF token: call `/api/v1/auth/csrf` again (it rotates after login and logout) |
| `ports are not available ... 3306` from Docker | Another MySQL uses 3306: set `DB_PORT=3307` in `.env` and run `docker compose up -d mysql` again |
| Frontend shows "Can't reach PlacementHub" | The backend isn't running on 8080 (or set `BACKEND_URL` before `npm run dev`) |
| `Port 5173 is in use` | Another Vite server is running; stop it (the port is strict so the proxy and cookies stay predictable) |
| `Schema-validation: wrong column type` | An entity and a migration disagree. Fix it with a **new** migration; never edit an applied one |
