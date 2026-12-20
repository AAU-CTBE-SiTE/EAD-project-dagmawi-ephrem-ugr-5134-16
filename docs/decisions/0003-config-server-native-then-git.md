# ADR-0003: Config Server — Local `native` Profile First, Independent GitHub Repo Later

- **Status:** Accepted
- **Date:** 2026-12-20

## Context
JamBridge uses Spring Cloud Config for centralized configuration across services. However, requiring a remote GitHub config repo from day one slows down local iteration because every configuration tweak requires committing and pushing before testing.

## Decision
1. Start `infrastructure/config-server` using the Spring Cloud Config **`native` profile**, reading config files from a local directory inside the repository during early development and offline Docker Compose runs.
2. Keep configuration keys structured cleanly by application name and profile (`application.yml`, `identity-service.yml`, `collaboration-service.yml`, etc.) so they can be lifted directly into an **independent GitHub configuration repository** later without changing service code.
3. Never store secrets (database passwords, RSA private keys) in either the local config files or the future GitHub config repo; inject secrets via environment variables.

## Consequences
- **Pros:** Fast local iteration and reliable offline/CI startup; smooth transition to GitHub-backed config by switching active profile and `CONFIG_SERVER_GIT_URI`.
- **Cons:** Developers must remember to keep the `native` config directory in sync until the standalone GitHub config repo is introduced.
