# Bootstrap

The composition root, and the module that starts the system. `Platform.inMemory(clock)` builds every module
with its adapters and connects the events between modules. `LearningPlatformApplication` starts it as a
Spring Boot application with the REST API. Nothing depends on this module (instability 1).

## Main parts

- `Platform`: all use-case services in one place, and the list of event subscriptions
- `LearningPlatformApplication`: `main`; runs the web server and imports the `rest-api` controllers
- `PlatformConfiguration`: hands `Platform`'s services to Spring; picks the password-hash strength
- `PlatformSetup`: on first run, creates the first administrator from environment variables (A-12) and seeds
  the curriculum (A-01, A-05)
- `InMemoryEventBus`: synchronous delivery, with `published()` for debugging
- `CurriculumSeed`: Uganda S1–S6 and four core subjects (A-01, A-05)

## Tests

- SRS journeys end to end: `PremiumGuideJourneyTest`, `LessonJourneyTest`, `AccountJourneyTest`
- HTTP tests against the running server, in `http/`: `AuthenticationApiTest`, `ProfileApiTest`, `UserAdminApiTest`
- Architecture rules: `ArchitectureTest`, `DependencyStabilityTest`

## Configuration

| Setting (environment variable) | Meaning |
|---|---|
| `PLATFORM_SETUP_ADMINISTRATOR_CONTACT` | email or phone of the first administrator |
| `PLATFORM_SETUP_ADMINISTRATOR_PASSWORD` | their password (at least 8 characters) |
| `SERVER_PORT` | HTTP port, 8080 by default |

Never put real values in `application.properties`; it is committed.

## Facts

- **Depends on:** every module, including rest-api; Spring Boot
- **SRS:** SRS 9, 12.1, 12.2, 14.2
- **Tests:** `mvn -pl bootstrap -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)
