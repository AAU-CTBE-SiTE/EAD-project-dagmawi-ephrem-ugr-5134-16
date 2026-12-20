# ADR-0002: Asymmetric JWT Authentication (RS256 + JWKS)

- **Status:** Accepted
- **Date:** 2026-12-20

## Context
`identity-service` handles registration, login, and token issuance. `gateway`, `collaboration-service`, and `ai-discovery-service` must authenticate requests and enforce user identity and roles without sharing signing secrets across every service.

## Decision
1. Sign access tokens using **RS256** (RSA asymmetric keypair) inside `identity-service`.
2. Only `identity-service` possesses the RSA **private key** (loaded via environment/file path, never committed to Git).
3. Expose the public key via a **JWKS endpoint** (e.g., `/oauth2/jwks` or `/.well-known/jwks.json`) in `identity-service`.
4. **Validate JWTs at both layers (defense-in-depth):**
   - `gateway` validates signature/expiry for incoming traffic and handles CORS centrally.
   - Each downstream Spring Boot service validates the Bearer token as a JWT Resource Server using the public key/JWKS rather than blindly trusting forwarded `X-User-*` headers.
5. `ai-discovery-service` forwards the caller's Bearer JWT on read-only calls to `identity-service` and `collaboration-service` so discoverability and visibility rules are enforced everywhere.

## Consequences
- **Pros:** Eliminates shared signing secrets across services; reduces blast radius if a downstream service is compromised; standard OAuth2 Resource Server integration in Spring Security.
- **Cons:** Slightly more initial key-management setup (generating local dev keypairs or ephemeral dev keys) and JWKS reachability/caching configuration.
