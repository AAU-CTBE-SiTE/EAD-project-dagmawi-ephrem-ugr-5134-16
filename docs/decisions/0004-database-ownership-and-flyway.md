# ADR-0004: Separate Database Ownership & Flyway Migrations

- **Status:** Accepted
- **Date:** 2026-12-20

## Context
`identity-service` and `collaboration-service` must maintain independent data ownership. `ai-discovery-service` is stateless and owns no database. Relying on Hibernate `ddl-auto: update` leads to schema drift and fragile deployments.

## Decision
1. Provision separate PostgreSQL databases: `identity_db` (owned exclusively by `identity-service`) and `collaboration_db` (owned exclusively by `collaboration-service`).
2. Cross-service references store UUID identifiers only (no cross-database joins or foreign keys). `identity-service` provides a batch summary endpoint for UI/display lookups.
3. Manage all schema evolution with **Flyway** migrations (`src/main/resources/db/migration/V{N}__{description}.sql`) and configure Hibernate with `spring.jpa.hibernate.ddl-auto=validate`.

## Consequences
- **Pros:** Deterministic, version-controlled schemas across local dev, Docker Compose, and CI; clean microservice boundaries.
- **Cons:** Every schema change requires writing an explicit SQL migration file.
