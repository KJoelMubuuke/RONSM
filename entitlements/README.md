# Entitlements

Who may open which premium resource. Kept apart from purchases (SRS 10.3), so access survives device changes and a refund can remove exactly what a purchase granted.

## Main parts

- `api.EntitlementQueries` — has this user access? what do they own? who owns this?
- `api.EntitlementGrants` — grant after a verified payment, revoke after a refund (used by Commerce only)
- `EntitlementService` — grants are idempotent per purchase (FR-070)

## Facts

- **Depends on:** shared-kernel
- **SRS:** SRS 10.3, FR-047, FR-070; assumption A-20
- **Tests:** `mvn -pl entitlements -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.entitlements
├── api              used by other modules
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory implementations of the ports
```
