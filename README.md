# PlacementHub

**AI-powered placement intelligence and career decision support for college students.**

PlacementHub reads a student's college inbox (read-only, with consent) and turns placement emails into structured opportunities. It checks eligibility deterministically, adds company and location context, recommends opportunities with an explainable weighted model, and tracks applications end to end.

> 🚧 **Status: Phase 2 in progress.** Working today: email/password accounts, the student profile, and **pasting a placement email** to get a structured opportunity with an explained, rule-based eligibility verdict (every value quoted from the email). Gmail sync, a real LLM provider and recommendations are not built yet. See [docs/TASKS.md](docs/TASKS.md) for progress.

## Documentation
| Doc | Contents |
|---|---|
| [PRD](docs/PRD.md) | Problem, personas, MVP, functional and non-functional requirements |
| [Architecture](docs/ARCHITECTURE.md) | Modular monolith, diagrams, folder structure, page map |
| [Database](docs/DATABASE.md) | Schema, ER diagrams, indexes, retention |
| [API](docs/API.md) | REST conventions and endpoints |
| [Security](docs/SECURITY.md) | Threat model, auth, OAuth tokens, AI prompt-injection defenses |
| [Integrations](docs/INTEGRATIONS.md) | Gmail, Gemini, company/review/location data availability |
| [Tasks](docs/TASKS.md) | Timeline, phase checklist, risks |
| [Decisions](docs/DECISIONS.md) | ADRs and stack compatibility findings |
| [Evaluation](docs/EVALUATION.md) | Measured accuracy of the email reader on 50 labelled emails |

## Technology stack
React 19 + TypeScript + Vite + Tailwind + TanStack Query · Spring Boot (Java 21) · MySQL 8.4 + Flyway · Google OAuth 2.0 + Gmail API · Gemini (behind a provider-independent interface) · Docker Compose

## Quick start
```powershell
Copy-Item .env.example .env        # then set the two DB passwords
docker compose up -d mysql
cd backend; .mvnw.cmd spring-boot:run   # terminal 1
cd frontend; npm ci; npm run dev        # terminal 2 → http://localhost:5173
```

Full guide: [docs/SETUP.md](docs/SETUP.md) · Tests: [docs/TESTING.md](docs/TESTING.md)
