# ADR-0006: Standardized API Error Format (RFC 7807 `ProblemDetail`)

- **Status:** Accepted
- **Date:** 2026-12-20

## Context
Three Spring Boot services and a Spring Cloud Gateway serve the Next.js frontend and AI Discovery assistant. Consistent error responses simplify frontend error handling, debugging, and API documentation.

## Decision
Use Spring Framework's built-in **RFC 7807 `ProblemDetail`** format across all backend services (`@RestControllerAdvice` global exception handler) and security handlers (`401`/`403`), including:
- `type` (stable error URI/code)
- `title` (short summary)
- `status` (HTTP status code)
- `detail` (human-readable message safe for clients)
- `instance` (request path)
- Optional extension properties (e.g., `errors` map for validation failures, `traceId` once tracing is wired)

## Consequences
- **Pros:** Native to Spring Boot 3, predictable contract for Axios/TanStack Query, avoids leaking stack traces to clients.
- **Cons:** Every service needs a small consistent exception-handler baseline (acceptable given standalone `pom.xml` layout).
