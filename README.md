# RONSM Academic Learning Platform

[![Tests](https://github.com/KJoelMubuuke/RONSM/actions/workflows/tests.yml/badge.svg)](https://github.com/KJoelMubuuke/RONSM/actions/workflows/tests.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791)

A learning platform for secondary-school students (S1–S6). Students watch recorded lessons, read academic
materials, download free examination question papers and buy premium worked-solution guides. Content creators
upload material, and administrators review, publish, price and manage it.

| | |
|---|---|
| **Web app** | https://frontend-gold-six-83.vercel.app |
| **API health** | https://ronsm-api.onrender.com/api/health |

## Contents

- [Features](#features)
- [Technology](#technology)
- [Architecture](#architecture)
- [Project structure](#project-structure)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [Testing](#testing)
- [Deployment](#deployment)
- [Documentation](#documentation)
- [Current limitations](#current-limitations)

## Features

**Students**
- Register, sign in, choose a class, and manage their profile and password
- Browse lessons, materials, question papers and premium guides by class, subject and topic
- Watch recorded lessons with resume and transcripts, and follow their learning progress
- Download free question papers; preview and buy premium guides
- Keep copies for offline use, save items for later, and see a personal dashboard
- Ask for help, report errors in guides, and receive notifications

**Content creators**
- Upload lessons, materials, question papers and premium guides, and submit them for review
- Follow the status of their own submissions

**Administrators**
- Review, approve, publish, feature, price and archive content
- Manage users and roles, transactions and refunds, and support requests
- Read the audit log and sales reports, and change platform settings

The web app has 70 screens, all connected to the API.

## Technology

| Layer | Technology |
|---|---|
| Backend | Java 21, Maven, Spring Boot 4.1 (web layer only) |
| Database | PostgreSQL, one schema per module, migrations with Flyway |
| File storage | Cloudflare R2 (S3-compatible), with time-limited signed links |
| Frontend | HTML, Tailwind CSS and plain JavaScript modules, with no build step |
| Testing | JUnit, Testcontainers (PostgreSQL), and `node --test` for the frontend |
| CI | GitHub Actions |
| Hosting | Render (API, Docker), Vercel (web app), Neon (PostgreSQL) |

## Architecture

The backend is a **modular monolith** built with Domain-Driven Design and Clean Architecture.

- Each business area is a Maven module with the same layers: `api`, `domain`, `application` and `infrastructure`.
- Modules talk to each other only through their `api` packages.
- The business modules are plain Java. Spring Boot lives only in the two outer modules, `rest-api` and `bootstrap`.
- Business rules depend on interfaces (ports), so they run in memory in tests and on PostgreSQL in production.
- Each HTTP request runs in one database transaction.
- Architecture tests fail the build if a module reaches into another module's internals, or if the domain
  depends on infrastructure.

The frontend mirrors the same modules and layers (`application`, `infrastructure`, `ui`).

See [docs/architecture.md](docs/architecture.md) for the module diagram, dependency metrics and design decisions.

## Project structure

```
shared-kernel   shared types: IDs, roles, money, events, audit and errors
curriculum      education levels, subjects and topics
entitlements    who may open which premium resource
accounts        registration, sign-in, sessions, profiles, roles and password reset
content         lessons, materials, papers and guides; review, publication and search
commerce        purchases, payment verification, history, refunds and sales reports
learning        history, resume position, progress, saved items and the dashboard
support         help requests, guide-error reports and feedback
notifications   inbox, preferences and announcements
rest-api        HTTP endpoints
bootstrap       wiring, application start-up, and end-to-end and architecture tests
frontend        the web app (not a Maven module)
```

Inside each module:

```
com.learningplatform.<module>
├── api              the only package other modules may use
├── domain           entities and value objects
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory and PostgreSQL implementations
```

## Getting started

**You need:** JDK 21, Maven 3.8+, Node.js 18+, and Docker (for the database and the storage tests).

### 1. Start a database

```bash
docker run -d --name ronsm-db \
  -e POSTGRES_USER=ronsm -e POSTGRES_DB=ronsm -e POSTGRES_PASSWORD='choose-a-password' \
  -p 127.0.0.1:5432:5432 -v ronsm-data:/var/lib/postgresql/data postgres:16-alpine
```

The API creates and updates its tables itself at start-up.

### 2. Start the API

```bash
mvn -DskipTests package
SPRING_DATASOURCE_PASSWORD='choose-a-password' \
PLATFORM_SETUP_ADMINISTRATOR_CONTACT=admin@example.com \
PLATFORM_SETUP_ADMINISTRATOR_PASSWORD='a-strong-password' \
java -jar bootstrap/target/bootstrap-0.1.0-SNAPSHOT.jar
```

The API runs on http://localhost:8080. On the first start it creates the administrator and seeds the
curriculum (S1–S6, four subjects).

### 3. Start the web app

```bash
cd frontend
npm start        # http://localhost:3000
```

The development server serves the screens and forwards `/api` requests to the API.

## Configuration

All settings are environment variables. Secrets are never stored in the repository.

| Variable | Required | Purpose |
|---|---|---|
| `SPRING_DATASOURCE_URL` | in production | Database address. A JDBC URL, or a `postgresql://user:password@host/db` string as Neon shows it |
| `SPRING_DATASOURCE_USERNAME` | in production | Database user (taken from the URL when it contains one) |
| `SPRING_DATASOURCE_PASSWORD` | yes | Database password (taken from the URL when it contains one) |
| `PLATFORM_SETUP_ADMINISTRATOR_CONTACT` | first start | Email of the first administrator |
| `PLATFORM_SETUP_ADMINISTRATOR_PASSWORD` | first start | Password of the first administrator (at least 8 characters) |
| `PLATFORM_STORAGE_ENDPOINT` | for files | S3 endpoint, for example `https://<account-id>.r2.cloudflarestorage.com` |
| `PLATFORM_STORAGE_BUCKET` | for files | Bucket name |
| `PLATFORM_STORAGE_ACCESS_KEY` | for files | Storage access key ID |
| `PLATFORM_STORAGE_SECRET_KEY` | for files | Storage secret key |
| `PLATFORM_STORAGE_REGION` | no | Storage region (default `auto`) |
| `PLATFORM_PAYMENTS_MODE` | no | `test` turns on the test payment provider, in which no money moves; `flutterwave` takes real MTN and Airtel Mobile Money |
| `PLATFORM_FLUTTERWAVE_SECRET_KEY` | with `flutterwave` | Flutterwave secret key (`FLWSECK_TEST-…` for testing, `FLWSECK-…` live) |
| `PLATFORM_WEB_URL` | with `flutterwave` | The web app's address, where Flutterwave sends the student back |

Without the storage variables the API still runs, but uploading and opening files answers `503`.

## Testing

```bash
mvn test                      # every backend module
mvn -pl commerce -am test     # one module and what it depends on
cd frontend && npm test       # the web app
```

The backend suite covers business rules (in memory), PostgreSQL storage (Testcontainers), HTTP endpoints
against the running server, and the architecture rules. GitHub Actions runs every test on each push and pull
request, and keeps the built API jar as an artifact.

## Deployment

| Part | Host | Configuration |
|---|---|---|
| API | Render (Docker) | [render.yaml](render.yaml) and [Dockerfile](Dockerfile); health check at `/api/health` |
| Web app | Vercel | [frontend/vercel.json](frontend/vercel.json); `/api` is forwarded to the API |
| Database | Neon PostgreSQL | address set with `SPRING_DATASOURCE_URL` |
| Files | Cloudflare R2 | the `PLATFORM_STORAGE_*` variables; CORS allows the web app's origin |

Every merge into `main` deploys the API and the web app automatically.

## Documentation

| Document | Contents |
|---|---|
| [rest-api/README.md](rest-api/README.md) | Every endpoint, with who may call it, request, response and status codes |
| [docs/architecture.md](docs/architecture.md) | Modules, layers, dependencies, storage and transactions |
| [docs/traceability.md](docs/traceability.md) | Each SRS requirement (FR-001 to FR-072) mapped to code and tests |
| [docs/assumptions.md](docs/assumptions.md) | Decisions the SRS leaves open, each with its reason and test |
| [docs/TDD.md](docs/TDD.md) | The test-driven approach and a catalogue of the tests |
| [frontend/README.md](frontend/README.md) | How the web app is built, run and tested |
| [frontend/docs/screens.md](frontend/docs/screens.md) | All 70 screens with their SRS references |

Each module also has its own `README.md`.

## Current limitations

- **Payments:** MTN and Airtel Mobile Money through Flutterwave (`PLATFORM_PAYMENTS_MODE=flutterwave`). Live
  payments start once the Flutterwave account is approved; until then its test keys, or the built-in test provider
  (`PLATFORM_PAYMENTS_MODE=test`), are used.
- **Push notifications:** notifications appear in the in-app inbox; sending them to phones is behind the
  `PushSender` interface and not connected to a push service yet.
- **Mobile app:** the web app comes first; a mobile app can use the same REST API.
