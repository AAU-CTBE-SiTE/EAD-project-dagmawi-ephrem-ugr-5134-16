# JamBridge

> **Turn musical ideas into organized collaborations.**

JamBridge is a musician collaboration platform built around a core MVP loop:

**`Discover → Recruit → Collaborate → Complete`**

It brings together musician discovery, collaboration opportunities, application recruitment, project formation, task coordination, in-app notifications, and natural-language AI-assisted discovery.

## Architecture Overview

- **Frontend (`frontend/`):** Next.js, React, TypeScript, Tailwind CSS, shadcn/ui, TanStack Query, React Hook Form, Zod
- **Backend (`backend/`):**
  - `identity-service` — Auth (BCrypt + RS256/JWKS), musician profiles, roles/genres/skills, musician discovery (`identity_db`)
  - `collaboration-service` — Opportunities, applications, transaction-safe recruitment & project creation, tasks, notifications (`collaboration_db`)
  - `ai-discovery-service` — Stateless natural-language discovery assistant (Spring AI + Ollama), read-only calls grounded in live platform data
- **Infrastructure (`infrastructure/`):**
  - `config-server` — Spring Cloud Config (local `native` profile initially; independent GitHub config repo later)
  - `eureka-server` — Netflix Eureka service discovery
  - `gateway` — Spring Cloud Gateway (API entry point, routing, centralized CORS)
- **Deployment & Observability (`deployment/`):** Docker Compose, PostgreSQL, optional Ollama profile, OpenTelemetry + Jaeger
- **Docs (`docs/`):** Architecture diagrams, API specs / Postman collections, and Architecture Decision Records (ADRs)

## Repository Layout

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
│   └── observability/
├── docs/
│   ├── architecture/
│   ├── api/
│   └── decisions/
├── .github/
│   └── workflows/
├── PLAN.md
└── README.md
```

## Planning & Task Tracking

All committable tasks (`JAM-01` through `JAM-39` plus optional stretch items) are tracked in [PLAN.md](PLAN.md).

### Commit Convention

`<type>(JAM-XX): <imperative summary>`

Example: `feat(JAM-10): implement JWT authentication and Spring Security config`
