# Bootstrap

The composition root. `Platform.inMemory(clock)` builds every module with its adapters and connects the events between modules. Nothing depends on this module (instability 1).

## Main parts

- `Platform` — all use-case services in one place, and the list of event subscriptions
- `InMemoryEventBus` — synchronous delivery, with `published()` for debugging
- `CurriculumSeed` — Uganda S1–S6 and four core subjects (A-01, A-05)
- Tests: SRS journeys end to end (`PremiumGuideJourneyTest`, `LessonJourneyTest`, `AccountJourneyTest`) and the architecture rules (`ArchitectureTest`, `DependencyStabilityTest`)

## Facts

- **Depends on:** every module
- **SRS:** SRS 9, 12.1, 12.2, 14.2
- **Tests:** `mvn -pl bootstrap -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)
