# Academic Learning Platform: backend

The backend of a mobile learning platform for secondary-school students. Students watch recorded
lessons, read academic materials and download **free examination question papers**. They can buy
**premium worked-solution guides** for those papers. Teachers upload content, and administrators review,
publish and price it.

It implements the domain and use cases of the project's Software Requirements Specification (SRS),
sections 6.1–6.10 and 12. See [docs/traceability.md](docs/traceability.md) for each requirement.

- **Plain Java 21 + Maven**, organised as a **modular monolith** following **DDD**, **Clean Architecture**,
  **SOLID** and the **component principles**.
- **Built test-first (TDD).** 337 tests run in seconds. See [docs/TDD.md](docs/TDD.md).
- **No framework, database or HTTP yet.** Storage is in memory behind interfaces (ports), so those can be
  added later without touching the business rules.

## Quick start

Requirements: JDK 21 and Maven 3.8 or later.

```bash
mvn test                     # build every module and run all tests
mvn -pl commerce -am test    # one module (plus what it depends on)
```

## Project structure

One Maven module per business area (bounded context):

```
shared-kernel   IDs, Role/Actor, Money, events, audit and error types shared by all modules
curriculum      education levels, subjects, topics
entitlements    who may open which premium resource
accounts        registration, sign-in, sessions, password reset, profile, roles
content         lessons, materials, question papers, premium guides, review and publication, search
commerce        purchases, payment verification, transaction history, refunds, sales reports
learning        viewing history, resume position, completion, saved items, dashboard
support         guide-error reports, payment problems, feedback
notifications   inbox, push, promotional opt-in, announcements
bootstrap       wires everything together (Platform); end-to-end and architecture tests
```

Each module folder has its own `README.md` saying what it does and which SRS sections it covers.
Inside every module the packages are the same:

```
com.learningplatform.<module>
├── api              the only package other modules may use
├── domain           business rules: entities and value objects
├── application      use cases (services)
│   └── port         interfaces the use cases need (repositories, gateways)
└── infrastructure   implementations of the ports (in memory for now)
```

Tests check these rules automatically. A module that imports another module's internals, or a domain class
that imports infrastructure, fails the build.

## Where to start reading

1. **[docs/architecture.md](docs/architecture.md)**: modules, layers, how modules communicate, the
   dependency principles with real numbers, and a debugging guide.
2. **A journey test**, for example
   [PremiumGuideJourneyTest](bootstrap/src/test/java/com/learningplatform/bootstrap/PremiumGuideJourneyTest.java).
   It runs SRS 12.1 (a student buys a guide) through the real wiring. Put a breakpoint in it and step in.
3. **One module from the inside out**, for example `commerce`:
   - `domain/PaymentStatus` (the status rules)
   - `domain/Purchase`
   - `application/PurchaseService` (the use cases)
   - `infrastructure/FakePaymentGateway`
   - their tests

Using the platform from code:

```java
Platform platform = Platform.inMemory(Clock.systemUTC());

platform.authentication().registerFirstAdministrator("admin@school.ug", "a-strong-password");
Actor admin = platform.authentication().authenticate(
        platform.authentication().signIn("admin@school.ug", "a-strong-password").token());
SeededCurriculum curriculum = CurriculumSeed.ugandaSecondary(platform.curriculum(), admin);
// ... upload content with platform.authoring(), publish with platform.publication(), and so on.
```

## Documentation

| File | What it holds |
|---|---|
| [docs/architecture.md](docs/architecture.md) | Structure, the reasons for it, and how to extend it (database, REST, Spring Boot, real payments) |
| [docs/TDD.md](docs/TDD.md) | How the code was test-driven, the red and green log per module, and a catalogue of every test by module |
| [docs/traceability.md](docs/traceability.md) | FR-001 … FR-072: where each is implemented and which test checks it |
| [docs/assumptions.md](docs/assumptions.md) | Every decision the SRS left open (A-01 … A-34), each with its reason and test |

## Not built yet

These are outside this stage by design. Each has an interface ready:

- REST API
- database
- real payment providers (`PaymentGateway`)
- file and video storage (`StorageReference`)
- Firebase push (`PushSender`)
- Spring Boot

The open business decisions are listed at the end of [docs/assumptions.md](docs/assumptions.md).
