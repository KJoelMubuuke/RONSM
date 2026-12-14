# Academic Learning Platform

The backend and web screens of a mobile learning platform for secondary-school students. Students watch recorded
lessons, read academic materials and download **free examination question papers**. They can buy
**premium worked-solution guides** for those papers. Teachers upload content, and administrators review,
publish and price it.

It implements the domain and use cases of the project's Software Requirements Specification (SRS),
sections 6.1–6.10 and 12. See [docs/traceability.md](docs/traceability.md) for each requirement.

- **Plain Java 21 + Maven**, organised as a **modular monolith** following **DDD**, **Clean Architecture**,
  **SOLID** and the **component principles**.
- **Built test-first (TDD).** 533 tests: the business rules run in seconds, 90 HTTP tests start the real
  server, and the storage tests run against a real PostgreSQL. See [docs/TDD.md](docs/TDD.md).
- **REST API on Spring Boot 4.1**, in two outer modules only (`rest-api`, `bootstrap`). The business modules
  stay plain Java.
- **PostgreSQL**, one schema per module, created and updated by Flyway at start-up. Data survives a restart
  (SRS 7.3). The business rules only see interfaces (ports), so they run in memory in their own tests.
- **One transaction per HTTP request**: a request that fails part-way keeps none of its changes.
- **Web screens** in [frontend/](frontend/README.md): the 70 screens of the approved Stitch design, one folder per
  module, built test-first with the same layers (316 tests, `node --test`). The account and curriculum screens, the student
  content screens, the four Add content screens, the review screens, the published and archived lists, the four management lists and the two Edit screens call the API; the others show the design until their modules get endpoints.

## Quick start

Requirements: JDK 21, Maven 3.8 or later, and Docker (the storage and HTTP tests start PostgreSQL in a container).

```bash
mvn test                     # build every module and run all tests
mvn -pl commerce -am test    # one module (plus what it depends on)
```

GitHub Actions runs every backend and frontend test on each push and pull request
([.github/workflows/tests.yml](.github/workflows/tests.yml)), so a full run does not need your computer.
When the backend tests pass, the run also keeps the runnable API jar for 7 days, so you can run the API
without building it yourself: `gh run download <run id> --name api-jar`.

## Run the API

### 1. Create the database (once)

The API expects a PostgreSQL database called `ronsm`, owned by a user `ronsm`, on localhost:5432.
Pick one of the two ways below.

With PostgreSQL installed on this machine (it asks for the new user's password):

```bash
sudo -u postgres createuser --pwprompt ronsm
sudo -u postgres createdb --owner ronsm ronsm
```

Or with Docker (the data is kept in the `ronsm-data` volume):

```bash
docker run -d --name ronsm-db --restart unless-stopped \
  -e POSTGRES_USER=ronsm -e POSTGRES_DB=ronsm -e POSTGRES_PASSWORD='choose-a-database-password' \
  -p 127.0.0.1:5432:5432 -v ronsm-data:/var/lib/postgresql/data postgres:16-alpine
```

You don't create any tables. The API creates and updates them itself at every start.

### 2. Start the API

```bash
mvn -DskipTests package
SPRING_DATASOURCE_PASSWORD='the-database-password' \
PLATFORM_SETUP_ADMINISTRATOR_CONTACT=admin@example.com \
PLATFORM_SETUP_ADMINISTRATOR_PASSWORD='choose-a-strong-password' \
java -jar bootstrap/target/bootstrap-0.1.0-SNAPSHOT.jar
```

The API listens on http://localhost:8080 (change it with `--server.port=9090`). On the first start it creates
that administrator and seeds the curriculum (S1–S6, four subjects). Later starts find them already there and
keep everything.

To try payments without moving money, also set `PLATFORM_PAYMENTS_MODE=test`: the test provider then stands in
for a real one (assumption A-38). Leave it unset where real students buy, until a provider is chosen.

Passwords are only ever read from environment variables, never from a committed file. For a database
elsewhere, also set `SPRING_DATASOURCE_URL` (for example `jdbc:postgresql://db.example.com:5432/ronsm`) and
`SPRING_DATASOURCE_USERNAME`.

Try it:

```bash
curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
     -d '{"contact":"amina@example.com","password":"amina-pass-1"}'
curl -X POST localhost:8080/api/auth/sign-in -H 'Content-Type: application/json' \
     -d '{"contact":"amina@example.com","password":"amina-pass-1"}'     # returns a token
curl localhost:8080/api/me -H 'Authorization: Bearer <token>'
```

Every endpoint and error status is listed in [rest-api/README.md](rest-api/README.md).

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
rest-api        HTTP endpoints: JSON in, one use-case call, JSON out (accounts, curriculum, content and payments so far)
bootstrap       wires everything together (Platform) and starts the server; end-to-end, HTTP and architecture tests
frontend        the web screens (not a Maven module): see frontend/README.md
```

Each module folder has its own `README.md` saying what it does and which SRS sections it covers.
Inside every module the packages are the same:

```
com.learningplatform.<module>
├── api              the only package other modules may use
├── domain           business rules: entities and value objects
├── application      use cases (services)
│   └── port         interfaces the use cases need (repositories, gateways)
└── infrastructure   implementations of the ports (in memory and PostgreSQL)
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

Using the platform from code (in memory, as the journey tests do; `Platform.create(clock, hasher,
Storage.postgres(dataSource))` gives the same platform on PostgreSQL):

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
| [docs/architecture.md](docs/architecture.md) | Structure, the reasons for it, storage and transactions, and how to extend it (REST, real payments) |
| [docs/TDD.md](docs/TDD.md) | How the code was test-driven, the red and green log per module, and a catalogue of every test by module |
| [docs/traceability.md](docs/traceability.md) | FR-001 … FR-072: where each is implemented and which test checks it |
| [frontend/README.md](frontend/README.md) | The web screens: how to run and test them, which ones call the API, how they are built |
| [frontend/docs/screens.md](frontend/docs/screens.md) | Every screen with its SRS references and whether it is live |
| [docs/assumptions.md](docs/assumptions.md) | Every decision the SRS left open (A-01 … A-38), each with its reason and test |

## Not built yet

These are outside this stage by design. Each has an interface ready:

- REST endpoints for learning, support, notifications and the platform screens, and the screens that use them (they show the design until then)
- a real payment provider (`PaymentGateway`); the test provider stands in for it (A-38)
- file and video storage (`StorageReference`)
- Firebase push (`PushSender`)

The open business decisions are listed at the end of [docs/assumptions.md](docs/assumptions.md).
