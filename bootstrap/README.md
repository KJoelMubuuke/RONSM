# Bootstrap

The composition root, and the module that starts the system. `Platform.create(clock, hasher, storage)` builds
every module with its adapters, on PostgreSQL or in memory, and connects the events between modules. `LearningPlatformApplication` starts it as a
Spring Boot application with the REST API. Nothing depends on this module (instability 1).

## Main parts

- `Platform`: all use-case services in one place, and the list of event subscriptions
- `Storage`: every module's stores, `Storage.postgres(dataSource)` or `Storage.inMemory()`
- `DatabaseMigrations`: runs each module's Flyway migrations into its own schema at start-up
- `JdbcAuditTrail`: the audit trail in `platform.audit_entry` (SRS 7.3, 17.2)
- `LearningPlatformApplication`: `main`; runs the web server and imports the `rest-api` controllers
- `PlatformConfiguration`: migrates the database, builds `Platform` on PostgreSQL and hands its services to
  Spring; picks the password-hash strength; the clock ticks in microseconds (PostgreSQL's precision)
- `PlatformSetup`: on first run, creates the first administrator from environment variables (A-12) and seeds
  the curriculum (A-01, A-05), in one transaction; on later starts it does nothing
- `InMemoryEventBus`: synchronous delivery, with `published()` for debugging
- `CurriculumSeed`: Uganda S1–S6 and four core subjects (A-01, A-05)

## Tests

- SRS journeys end to end: `PremiumGuideJourneyTest`, `LessonJourneyTest`, `AccountJourneyTest`
- HTTP tests against the running server on its own PostgreSQL container, in `http/`: `AuthenticationApiTest`,
  `ProfileApiTest`, `UserAdminApiTest`, `DatabaseApiTest` (data in PostgreSQL, setup once, rollback)
- Storage tests against a real PostgreSQL (Docker), in `storage/`: one `Postgres…StorageTest` per module,
  `DatabaseMigrationsTest`, `PostgresAuditTrailTest`, and `PlatformRestartTest` (SRS 7.3)
- Architecture rules: `ArchitectureTest`, `DependencyStabilityTest`

## Configuration

| Setting (environment variable) | Meaning |
|---|---|
| `PLATFORM_SETUP_ADMINISTRATOR_CONTACT` | email or phone of the first administrator |
| `PLATFORM_SETUP_ADMINISTRATOR_PASSWORD` | their password (at least 8 characters) |
| `SPRING_DATASOURCE_PASSWORD` | the database user's password (required) |
| `SPRING_DATASOURCE_URL` | the database, `jdbc:postgresql://localhost:5432/ronsm` by default |
| `SPRING_DATASOURCE_USERNAME` | the database user, `ronsm` by default |
| `SERVER_PORT` | HTTP port, 8080 by default |

Never put real values in `application.properties`; it is committed. How to create the database is in the
[README](../README.md#1-create-the-database-once).

## Facts

- **Depends on:** every module, including rest-api; Spring Boot, Spring JDBC, Flyway, the PostgreSQL driver
- **SRS:** SRS 7.3, 9, 12.1, 12.2, 14.2
- **Tests:** `mvn -pl bootstrap -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)
