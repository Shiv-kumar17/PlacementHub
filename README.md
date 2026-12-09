# PlacementHub

**AI-powered placement intelligence and career decision support for college students.**

PlacementHub reads a student's college inbox (read-only, with consent) and turns placement emails into structured opportunities. It checks eligibility deterministically, adds company and location context, recommends opportunities with an explainable weighted model, and tracks applications end to end.

> 🚧 **Status: Phase 1 — foundation in progress.** Backend scaffold and session-based authentication are built; there is no frontend yet. See [docs/TASKS.md](docs/TASKS.md) for progress.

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

## Planned technology stack
React + TypeScript + Vite + Tailwind · Spring Boot (Java 21) · MySQL 8.4 + Flyway · Google OAuth 2.0 + Gmail API · Gemini (behind a provider-independent interface) · Docker Compose

Getting started: [docs/SETUP.md](docs/SETUP.md) · Tests: [docs/TESTING.md](docs/TESTING.md)
