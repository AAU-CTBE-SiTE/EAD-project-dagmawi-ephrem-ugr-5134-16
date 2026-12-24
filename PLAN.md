# JamBridge — Implementation & Task Plan

> **Tagline:** Turn musical ideas into organized collaborations.  
> **Core MVP Loop:** `Discover → Recruit → Collaborate → Complete`  
> **Source:** [JamBridge — Project Overview](https://docs.google.com/document/d/1qlXw7tWD2TWvTSde4dYWeak45fq4lOFW6YtfY25XeeI/edit?usp=drivesdk)  
> **Repository:** `C:\other\jam-bridge`

---

## 1. Architecture Summary

- **Frontend:** Next.js, React, TypeScript, Tailwind CSS, shadcn/ui, TanStack Query, Axios, React Hook Form, Zod
- **Backend (3 independent Spring Boot services):**
  1. `identity-service` — Auth, JWT, BCrypt, RBAC, musician profiles, musical roles/genres/skills/locations, musician discovery & filtering (`identity_db`)
  2. `collaboration-service` — Opportunities, applications & recruitment, transaction-safe project creation & membership, tasks, lifecycle, in-app notifications (`collaboration_db`)
  3. `ai-discovery-service` — Stateless natural-language discovery assistant (Spring AI + Ollama), structured criteria extraction, read-only calls to backend APIs, grounded explanations & fallback
- **Infrastructure:** Spring Cloud Gateway, Netflix Eureka, Spring Cloud Config (GitHub-backed + local `native` profile), PostgreSQL (separate DB per business service), Ollama, OpenTelemetry + Jaeger, Springdoc OpenAPI, JUnit 5 + Mockito, Docker + Docker Compose, GitHub Actions CI

### Locked Architectural Decisions

| Area | Decision |
| --- | --- |
| Build layout | Standalone `pom.xml` per Java service/infrastructure app (each independently buildable & containerizable) |
| Runtime & versions | JDK 23 locally, targeting **Java 21 LTS**; **Spring Boot `3.5.16`**, **Spring Cloud `2025.0.3`**, **Spring AI `1.0.1`** |
| Branching | Solo workflow directly on `main` (atomic `JAM-XX` commits; short-lived branches only for risky/experimental changes) |
| JWT authentication | Asymmetric **RS256 + JWKS** (only `identity-service` holds the private key; Gateway & downstream services validate via public key/JWKS) |
| Config Server | Start with local **`native` profile** (`infrastructure/config-server/src/main/resources/config` or local config dir), then migrate to an independent GitHub config repo later |

### Target Repository Layout

```text
jam-bridge/
├── frontend/
├── backend/
│   ├── identity-service/
│   ├── collaboration-service/
│   └── ai-discovery-service/
├── infrastructure/
│   ├── gateway/
│   ├── eureka-server/
│   └── config-server/
├── deployment/
│   ├── docker-compose.yml
│   └── observability/
├── docs/
│   ├── architecture/
│   ├── api/
│   └── decisions/
├── .github/
│   └── workflows/
├── PLAN.md
├── README.md
└── DEPLOYMENT.md
```

---

## 2. Commit & Branching Convention

- Each task below is designed as a **single committable unit** (one cohesive PR or commit).
- **Commit format:** `<type>(JAM-XX): <concise imperative summary>`
  - Examples:
    - `chore(JAM-01): initialize repository layout and baseline configs`
    - `feat(JAM-10): implement JWT authentication and Spring Security config`
    - `test(JAM-19): verify concurrent application acceptance prevents overfill`
- **Types:** `feat`, `fix`, `chore`, `docs`, `test`, `refactor`, `ci`, `infra`
- Keep each task passing compilation and its scoped tests before moving to the next ID.

### Status Legend
- `[ ]` Not started
- `[~]` In progress
- `[x]` Completed

---

## 3. Committable Task Breakdown

### Phase 1 — Foundation & Infrastructure

| ID | Status | Task | Key Deliverables / Done Criteria | Depends On |
| --- | :---: | --- | --- | --- |
| `JAM-01` | [x] | Repository scaffold & baseline config | Directory structure (`frontend/`, `backend/`, `infrastructure/`, `deployment/`, `docs/`, `.github/workflows/`), `.gitignore`, `.editorconfig`, `.env.example`, stub `README.md` | — |
| `JAM-02` | [x] | Architecture Decision Records (ADRs) | Short ADRs in `docs/decisions/` covering: JWT signing/validation (RS256 + JWKS vs shared secret), DB migrations (Flyway), Config Server (`native` + GitHub modes), concurrency locking for recruitment, API error format (`ProblemDetail`), and build layout (standalone `pom.xml` per service) | `JAM-01` |
| `JAM-03` | [x] | Config Server | `infrastructure/config-server` Spring Boot app, local `native` config directory for fast dev + GitHub-backed profile config, Actuator health endpoint | `JAM-02` |
| `JAM-04` | [x] | Eureka Service Discovery | `infrastructure/eureka-server` wired to Config Server, standalone dev config, dashboard reachable | `JAM-03` |
| `JAM-05` | [x] | Spring Cloud Gateway | `infrastructure/gateway` registered with Eureka, service-discovery routes, centralized CORS config, Actuator health | `JAM-04` |
| `JAM-06` | [x] | Backend service skeletons | Empty runnable skeletons for `identity-service`, `collaboration-service`, `ai-discovery-service` with Config/Eureka wiring, Actuator health, and standard `ProblemDetail` error handler baseline | `JAM-05` |
| `JAM-07` | [x] | PostgreSQL & baseline Docker Compose | `deployment/docker-compose.yml` for PostgreSQL (init script creating `identity_db` & `collaboration_db`), Config Server, Eureka, Gateway, and service skeletons; verify registration & Gateway routing end to end | `JAM-06` |
| `JAM-08` | [x] | Baseline CI workflow | `.github/workflows/ci.yml` compiling and running tests for infrastructure and backend services on push/PR | `JAM-06` |

### Phase 2 — Identity & Profiles (`identity-service`)

| ID | Status | Task | Key Deliverables / Done Criteria | Depends On |
| --- | :---: | --- | --- | --- |
| `JAM-09` | [x] | Identity DB schema & Flyway | PostgreSQL datasource (`ddl-auto: validate`), Flyway migrations for users, roles, musician profiles, musical roles, genres, skills, and indexes | `JAM-07` |
| `JAM-10` | [x] | Registration, login & JWT security | BCrypt password hashing, `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, JWT issuance, public key/JWKS (or agreed validation config), Spring Security RBAC | `JAM-09` |
| `JAM-11` | [x] | Cross-service JWT validation baseline | Consistent JWT validation filter/resource-server config for Gateway and downstream services (`collaboration-service`, `ai-discovery-service`) with clear 401/403 `ProblemDetail` responses | `JAM-10` |
| `JAM-12` | [x] | Musician profile CRUD & discoverability | Create/read/update own profile with multiple musical roles, genres, skills, experience level, location, collaboration mode (`REMOTE`/`ONSITE`/`HYBRID`), and discoverability toggle | `JAM-10` |
| `JAM-13` | [x] | Musician discovery & batch lookup APIs | Paginated search/filter endpoint (roles, genres, experience, skills, location, collaboration mode; respects discoverability) + lightweight batch profile summary endpoint by user IDs for `collaboration-service`/UI | `JAM-12` |
| `JAM-14` | [x] | Identity service tests | JUnit 5 + Mockito unit tests and security/controller slice tests for registration, duplicate email, login, JWT validation, profile ownership checks, and discovery filters | `JAM-13` |

### Phase 3 — Collaboration Lifecycle (`collaboration-service`)

| ID | Status | Task | Key Deliverables / Done Criteria | Depends On |
| --- | :---: | --- | --- | --- |
| `JAM-15` | [x] | Collaboration DB schema & Flyway | PostgreSQL datasource (`ddl-auto: validate`), Flyway migrations for opportunities, role requirements/positions, applications, projects, project members, tasks, notifications; unique constraints for `(opportunity_id, applicant_id)` active apps and `projects(opportunity_id)` | `JAM-11` |
| `JAM-16` | [x] | Opportunities CRUD & lifecycle | Create/edit/publish opportunities with required musical roles, available positions, genre, experience, location, mode, optional deadline; enforce lifecycle transitions (`DRAFT`, `OPEN`, `PAUSED`, `FILLED`, `CLOSED`, `EXPIRED` including lazy expiration check) | `JAM-15` |
| `JAM-17` | [x] | Opportunity discovery & filtering | Paginated search/filter API across roles, genres, experience, location, mode, status, and non-expired deadlines | `JAM-16` |
| `JAM-18` | [x] | Application submission & withdrawal | Apply to open opportunity (prevent self-application, duplicates, closed/expired/filled opportunities), applicant/owner listing endpoints, withdraw pending application | `JAM-16` |
| `JAM-19` | [ ] | Transaction-safe recruitment & auto-project | Owner accept/reject workflow using pessimistic locking (`SELECT ... FOR UPDATE`) to prevent overfilling positions; auto-create project on first accepted application and add subsequent accepted applicants to the same project; auto-mark role/opportunity `FILLED` when capacity is reached | `JAM-18` |
| `JAM-20` | [ ] | Project workspace, membership & tasks | Project read/update endpoints, ownership & membership rules, visibility (`PUBLIC`, `PRIVATE`, `INVITATION_ONLY` initially constrained), lifecycle (`ACTIVE`, `COMPLETED`, `CANCELLED`), simple task CRUD (create, assign to member, status update) | `JAM-19` |
| `JAM-21` | [ ] | Persistent in-app notifications | Notification entity + service hooks triggered on application submitted/withdrawn/accepted/rejected, project created/member joined, task assigned, project status changed; list, unread count, mark read/all read | `JAM-20` |
| `JAM-22` | [ ] | Collaboration service tests | JUnit 5 + Mockito unit/integration tests covering lifecycle transitions, unauthorized access, duplicate prevention, concurrent acceptance / overfill protection, auto-project creation, and notifications | `JAM-21` |

### Phase 4 — AI Discovery (`ai-discovery-service`)

| ID | Status | Task | Key Deliverables / Done Criteria | Depends On |
| --- | :---: | --- | --- | --- |
| `JAM-23` | [ ] | Spring AI & Ollama setup | Configure Spring AI + Ollama client, externalized model name & timeout settings, health check, optional Ollama profile in `deployment/docker-compose.yml` | `JAM-11` |
| `JAM-24` | [ ] | Structured criteria extraction | Prompt templates and typed output schema mapping natural-language queries into structured musician/opportunity search criteria with validation | `JAM-23` |
| `JAM-25` | [ ] | Read-only backend discovery integration | REST client/tools calling `identity-service` and `collaboration-service` discovery endpoints via Eureka/Gateway, forwarding the caller's JWT so hidden profiles and private/draft opportunities never leak | `JAM-13`, `JAM-17`, `JAM-24` |
| `JAM-26` | [ ] | Grounded responses, refinement & fallback | Generate explanations grounded strictly in returned backend records, suggest query refinements, enforce read-only guarantee (no mutating actions), add timeouts & graceful fallback when Ollama is unavailable or returns invalid output | `JAM-25` |
| `JAM-27` | [ ] | AI discovery service tests | JUnit 5 + Mockito tests covering criteria parsing, grounding with mocked backend data, JWT forwarding/authorization isolation, invalid LLM JSON, and Ollama downtime fallback | `JAM-26` |

### Phase 5 — Frontend Integration (`frontend`)

> *Tip:* `JAM-28` through `JAM-30` can optionally start immediately after `JAM-14` (vertical slice) to validate Gateway CORS, auth, and API contracts early.

| ID | Status | Task | Key Deliverables / Done Criteria | Depends On |
| --- | :---: | --- | --- | --- |
| `JAM-28` | [ ] | Next.js shell & client tooling | Scaffold Next.js (App Router, TypeScript, Tailwind CSS, shadcn/ui), API client (Axios + TanStack Query), React Hook Form + Zod helpers, responsive layout/nav shell, error boundary | `JAM-05` |
| `JAM-29` | [ ] | Auth UI & protected routes | Register/login/logout flows, session/token handling, auth context, route guards for authenticated pages | `JAM-10`, `JAM-28` |
| `JAM-30` | [ ] | Musician profile pages | View public musician profile, edit own profile (roles, genres, skills, experience, location, mode, discoverability toggle) with RHF + Zod validation | `JAM-12`, `JAM-29` |
| `JAM-31` | [ ] | Musician & opportunity discovery pages | Search/filter bars, URL-synced query params, pagination, empty/loading/error states for both musicians and opportunities | `JAM-13`, `JAM-17`, `JAM-29` |
| `JAM-32` | [ ] | Opportunity & application workflow UI | Create/edit/publish opportunity form, opportunity detail view, apply/withdraw actions, owner applicant review queue (accept/reject) showing live remaining positions | `JAM-19`, `JAM-31` |
| `JAM-33` | [ ] | Project workspace & notifications UI | Project list & detail view, member list, visibility/lifecycle controls, simple task list/board (create, assign, change status), notification dropdown/page with unread badge & mark-read actions | `JAM-21`, `JAM-32` |
| `JAM-34` | [ ] | AI discovery assistant UI | Natural-language query input, displayed extracted criteria chips, grounded musician/opportunity result cards with explanations, refinement prompts, clear degraded/fallback messaging | `JAM-26`, `JAM-29` |

### Phase 6 — Integration, Observability & Release Readiness

| ID | Status | Task | Key Deliverables / Done Criteria | Depends On |
| --- | :---: | --- | --- | --- |
| `JAM-35` | [ ] | Distributed tracing (OTel + Jaeger) | Add Micrometer Tracing / OpenTelemetry bridge across Gateway and all 3 services, Jaeger container & config in `deployment/observability/`, `traceId` in log pattern, verify end-to-end trace across Gateway → AI → Identity/Collaboration | `JAM-26` |
| `JAM-36` | [ ] | OpenAPI & Postman collection | Springdoc OpenAPI annotations/config per service, aggregated Swagger UI on Gateway (optional/documented), exported Postman collection under `docs/api/` covering the full MVP flow | `JAM-26` |
| `JAM-37` | [ ] | End-to-end verification tests | Integration/smoke test script covering `Register → Profile → Discover → Create Opportunity → Apply → Accept (auto-project) → Task → Notification → AI Discovery` + negative auth & overfill checks | `JAM-34`, `JAM-35` |
| `JAM-38` | [ ] | Full Docker Compose & CI hardening | Complete `deployment/docker-compose.yml` (infra, DBs, 3 backend services, frontend, Jaeger, optional `ai` profile for Ollama); extend GitHub Actions CI to lint/typecheck/build frontend and validate Docker builds | `JAM-35`, `JAM-37` |
| `JAM-39` | [ ] | Documentation & deployment guide | Finalize `README.md`, `DEPLOYMENT.md` (local dev, Docker Compose, env vars, Ollama setup), architecture diagram in `docs/architecture/`, and MVP completion checklist | `JAM-38` |

---

## 4. Optional Backlog (Time Permitting)

These correspond to the optional expansion buffer in the overview doc and are explicitly **post-MVP / stretch**:

| ID | Status | Task | Notes |
| --- | :---: | --- | --- |
| `JAM-OPT-01` | [ ] | Refresh token rotation & logout revocation | Strengthens auth beyond short-lived stateless access tokens |
| `JAM-OPT-02` | [ ] | Scheduled opportunity expiration job | Complements lazy read/apply expiration checks with background state sweep |
| `JAM-OPT-03` | [ ] | Direct musician invitations | Unlocks full `INVITATION_ONLY` project visibility workflow |
| `JAM-OPT-04` | [ ] | Portfolio links & media metadata | External links (SoundCloud/YouTube/Spotify) on musician profiles and projects |
| `JAM-OPT-05` | [ ] | Testcontainers integration suite | Spins up real PostgreSQL in CI for migration & locking tests |

---

## 5. Key Risks & Review Notes

1. **Roadmap numbering cleanup:** The original overview doc listed two Phase `6` sections (`Frontend integration` and `Integration and compliance`). This plan standardizes them into Phases `5` (Frontend) and `6` (Integration & Release Readiness), keeping backend expansions in Section 4 as optional stretch items.
2. **Decide JWT strategy early (`JAM-02` / `JAM-10`):** Prefer RS256 + JWKS over a shared HMAC secret so only `identity-service` holds the signing key. Validate JWTs at the Gateway *and* in each resource server (defense-in-depth, no blind trust in forwarded headers).
3. **Database migrations from day one:** Use Flyway + `spring.jpa.hibernate.ddl-auto=validate` per service instead of `ddl-auto=update`.
4. **Concurrency safety in recruitment (`JAM-19`):** Use pessimistic locking (`@Lock(PESSIMISTIC_WRITE)`) on the opportunity/role capacity row plus database unique constraints on active `(opportunity_id, applicant_id)` and `projects(opportunity_id)` to prevent overfilling or duplicate auto-created projects under simultaneous accepts.
5. **Cross-service user lookups:** Keep only `userId` references in `collaboration-service` and expose a batch profile lookup endpoint (`JAM-13`) in `identity-service` to avoid N+1 HTTP calls and preserve DB ownership.
6. **Config Server local dev ergonomics:** Support both a local `native` file profile (fast offline dev & CI) and the GitHub-backed profile so development doesn't stall on pushing config commits. Never commit secrets/private keys.
7. **AI Discovery security & latency:** Forward the user's JWT on read-only backend calls so non-discoverable profiles and private/draft opportunities never leak. Configure strict Ollama timeouts and deterministic fallback to structured filter search.
8. **Start frontend shell earlier if possible:** Building `JAM-28`–`JAM-30` right after `JAM-14` validates CORS, auth/cookie handling, pagination envelopes, and `ProblemDetail` error shapes well before Phase 5.
