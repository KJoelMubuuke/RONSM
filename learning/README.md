# Learning

The student's learning activity: what they opened, where to resume a lesson, which lessons are completed, saved resources, purchased library and the dashboard.

## Main parts

- `ProgressService` — viewing history from the `ResourceAccessed` event (FR-059, FR-060), resume position (FR-014), completion (FR-061)
- `LibraryService` — save for later (FR-016, FR-026, FR-063) and purchased resources (FR-046)
- `DashboardService` — recent, saved and purchased in one view (FR-062)
- `UsageReportService` — content usage for administrators (SRS 4.3)

## Facts

- **Depends on:** shared-kernel, content, entitlements
- **SRS:** SRS 6.7; assumptions A-28 to A-31
- **Tests:** `mvn -pl learning -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.learning
(no api package: no other module calls this one)
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory implementations of the ports
```
