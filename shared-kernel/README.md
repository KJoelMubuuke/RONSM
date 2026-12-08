# Shared kernel

The small set of value types every module agrees on. It depends on no other module, so it is the most stable part of the system (instability 0).

## Main parts

- `UserId`, `Role`, `Actor` — who is acting, and `requireAnyOf(...)` for role checks (FR-009)
- `Money` — an amount at its currency's precision; only equal currencies add up
- `ResourceType`, `ResourceRef` — a reference to any lesson, material, paper or guide
- `DomainEvent`, `EventPublisher` — how modules announce what happened
- `AuditEntry`, `AuditTrail` — the audit log of administrative actions (SRS 7.3)
- `AccessDeniedException`, `NotFoundException`, `ConflictException` — the shared error types

## Facts

- **Depends on:** none
- **SRS:** SRS 4, 7.3
- **Tests:** `mvn -pl shared-kernel -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)
