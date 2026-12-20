# ADR-0005: Recruitment Concurrency Safety & Automatic Project Creation

- **Status:** Accepted
- **Date:** 2026-12-20

## Context
In `collaboration-service`, accepting an application must:
- Prevent duplicate applications from the same musician to the same opportunity.
- Prevent available positions from being overfilled under concurrent accept requests.
- Automatically create a project when the first application is accepted, and add subsequent accepted applicants to that same project.

## Decision
1. Enforce a database **unique constraint** on active applications for `(opportunity_id, applicant_id)`.
2. Enforce a database **unique constraint** on `projects(opportunity_id)` so at most one project can ever exist per opportunity.
3. Execute application acceptance inside a single local `@Transactional` boundary using **pessimistic write locking** (`SELECT ... FOR UPDATE` / `@Lock(LockModeType.PESSIMISTIC_WRITE)`) on the target opportunity / role-requirement row before checking remaining slots, incrementing filled counts, creating or loading the project, and inserting project membership.
4. Enforce opportunity deadline expiration lazily on both read and apply/accept operations (so expired opportunities can never receive or accept applications even without a background job).

## Consequences
- **Pros:** Strongly prevents overfill and duplicate-project race conditions using standard PostgreSQL transactions without distributed locking infrastructure.
- **Cons:** Slight lock contention on concurrent accepts for the exact same opportunity (negligible at MVP scale).
