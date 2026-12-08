# Curriculum

Education levels, subjects and topics that every resource is classified under.

## Main parts

- `CurriculumService` — add and edit levels, create and rename subjects and topics (administrators only, audited)
- `api.CurriculumCatalog` — what other modules may ask: does this level, subject or topic exist?
- `domain` — `EducationLevel`, `Subject`, `Topic`, `Names` (trimmed, case-insensitive names)

## Facts

- **Depends on:** shared-kernel
- **SRS:** SRS 5, 6.10, FR-027; assumptions A-01 to A-06
- **Tests:** `mvn -pl curriculum -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.curriculum
├── api              used by other modules
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory implementations of the ports
```
