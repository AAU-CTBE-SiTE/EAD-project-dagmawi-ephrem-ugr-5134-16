# ADR-0001: Standalone `pom.xml` Per Service

- **Status:** Accepted
- **Date:** 2026-12-20

## Context
JamBridge contains six Java Spring Boot applications: three business/AI services (`identity-service`, `collaboration-service`, `ai-discovery-service`) and three infrastructure services (`config-server`, `eureka-server`, `gateway`). We need to choose between a Maven multi-module root parent POM and standalone `pom.xml` files per service.

## Decision
Use a **standalone `pom.xml` inside each service/infrastructure directory** with no shared Maven parent aggregator at the repository root.

## Consequences
- **Pros:**
  - True service independence; each service builds, tests, and containerizes in isolation.
  - Easier to extract any service into its own repository later if needed.
  - Docker build contexts remain small and cleanly scoped to one service folder.
- **Cons:**
  - Dependency versions (Java, Spring Boot, Spring Cloud, Spring AI) must be kept intentionally aligned across the six `pom.xml` files.
  - Root CI builds must iterate over each service directory (using a matrix or loop).
