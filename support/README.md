# Support

Problem reports and feedback from users, handled by administrators.

## Main parts

- `domain.SupportRequest` — a guide error must name the premium guide (FR-052); payment problems (FR-071); feedback
- `SupportService` — submit, my requests, the administrator's open queue, resolve (audited)

## Facts

- **Depends on:** shared-kernel, content
- **SRS:** FR-052, FR-071, SRS 4.3; assumption A-32
- **Tests:** `mvn -pl support -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.support
├── api              used by other modules
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory implementations of the ports
```
