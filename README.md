<div align="center">

# RONSM Academic Learning Platform

**Recorded lessons, study materials, free past papers and premium worked solutions for secondary-school students (S1–S6) in Uganda.**

[![Tests](https://github.com/KJoelMubuuke/RONSM/actions/workflows/tests.yml/badge.svg)](https://github.com/KJoelMubuuke/RONSM/actions/workflows/tests.yml)
[![Android app](https://github.com/KJoelMubuuke/RONSM/actions/workflows/android.yml/badge.svg)](https://github.com/KJoelMubuuke/RONSM/actions/workflows/android.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-336791?logo=postgresql&logoColor=white)
![License: all rights reserved](https://img.shields.io/badge/license-all%20rights%20reserved-lightgrey)

[**Live web app**](https://ronsm.org) ·
[Android app](#android-app) ·
[API reference](rest-api/README.md) ·
[Architecture](docs/architecture.md) ·
[Security](SECURITY.md)

<img src="docs/images/sign-in.png" alt="The RONSM sign-in screen on a desktop and on a phone" width="820">

</div>

---

## Table of contents

- [Overview](#overview)
- [Engineering practices](#engineering-practices)
- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Key design decisions](#key-design-decisions)
- [Project structure](#project-structure)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [Testing](#testing)
- [API quick start](#api-quick-start)
- [Deployment](#deployment)
- [Documentation](#documentation)
- [Contributing](#contributing)
- [Security](#security)
- [Status and roadmap](#status-and-roadmap)
- [License](#license)

## Overview

RONSM is a full-stack learning platform built from a Software Requirements Specification (SRS) for three kinds of users:

- **Students** learn from recorded lessons and materials, download free examination papers and buy premium guides.
- **Content creators** upload material and submit it for review.
- **Administrators** review, publish, price and manage everything.

| | |
|---|---|
| **72 of 72** functional requirements | traced to code and tests in [docs/traceability.md](docs/traceability.md) |
| **About 1,300** automated tests | about 680 backend and 600 web tests, run on every pull request |
| **90** REST endpoints | documented with roles, requests, responses and SRS references |
| **70** screens | on the web and in the Android app, from one codebase |
| **50** recorded decisions | each with its reason and the test that proves it, in [docs/assumptions.md](docs/assumptions.md) |

> **Try it:** open the [live web app](https://ronsm.org) and register as a student. Real payments are not switched on yet, so premium guides cannot be bought on the live site.

## Engineering practices

**Test-driven development.** Every change starts as a failing test, committed on its own, followed by the code that makes it pass and then the documentation. The history shows the red and green steps for each feature.

**Domain-Driven Design.** Each business area (accounts, curriculum, content, commerce, entitlements, learning, support, notifications) is a bounded context in its own Maven module. Modules react to each other through domain events. For example, when an account is erased, `AccountErased` is published and every module removes the data it owns.

**Clean architecture, enforced by tests.** [ArchitectureTest](bootstrap/src/test/java/com/learningplatform/bootstrap/ArchitectureTest.java) fails the build if:
- a module uses another module's internals instead of its `api` package;
- the domain depends on the application or infrastructure layers, or the application layer depends on infrastructure;
- an HTTP controller calls anything but use cases, or runs a request outside a single database transaction.

The web app has the same rules, checked by its own architecture test.

**SOLID, through ports and adapters.** Business rules depend on interfaces, so the same rules run in memory in tests and on PostgreSQL in production. Payment providers sit behind one interface: JJuma and Flutterwave are each a single adapter class, and adding another provider changes no business code.

**Requirements traceability.** Every functional requirement points to the code and tests that implement it. Questions the SRS leaves open are recorded as numbered decisions (A-01 to A-51), each with its reason and its test.

**Security by design.**
- Passwords are hashed with PBKDF2-HMAC-SHA256: 600,000 iterations and a random salt per password.
- Sign-in attempts and password-reset emails are rate-limited.
- Payments are confirmed with the provider on the server before content opens.
- Files are reached only through short-lived signed links.
- Every response carries security headers, and every administrative action is audited.
- No secret is stored in the repository. GitHub secret scanning and push protection guard it, and Dependabot watches the dependencies.

**Privacy and data retention.** A deleted account is erased after a 30-day grace period. An unused student account is erased after two years, with an email warning first. Erasure reaches every module. The [privacy policy](frontend/src/platform/pages/privacy-terms/PrivacyAndTerms.html) follows Uganda's Data Protection and Privacy Act 2019.

**Continuous integration and delivery.** Every pull request runs the backend tests (including PostgreSQL through Testcontainers), the web tests and, for app changes, the Android build. Every merge into `main` deploys the API and the web app. Database changes are versioned Flyway migrations, one schema per module.

**Conventional commits and reviewed merges.** Commits use `test:`, `feat:`, `fix:`, `refactor:` and `docs:` prefixes. Changes reach `main` through pull requests with passing checks, and `main` is protected against force-pushes and deletion.

## Features

<details open>
<summary><b>Students</b></summary>

- Register, sign in, choose a class, and manage their profile and password
- Reset a forgotten password by email, and delete their account (it is erased 30 days later unless they sign in again)
- Browse lessons, materials, question papers and premium guides by class, subject and topic
- Watch recorded lessons with resume and transcripts, and follow their learning progress
- Download free question papers; preview and buy premium guides with Mobile Money or a card
- Buy a daily, weekly or monthly lesson pass that opens every premium lesson in every class
- Keep copies for offline use, save items for later, and see a personal dashboard
- Ask for help, report errors in guides, and receive notifications

</details>

<details>
<summary><b>Content creators</b></summary>

- Upload lessons, materials, question papers and premium guides, and submit them for review
- Follow the status of their own submissions

</details>

<details>
<summary><b>Administrators</b></summary>

- Review, approve, publish, feature, price and archive content
- Manage users and roles, transactions and refunds, and support requests
- Read the audit log and sales reports, and change platform settings and lesson pass prices

</details>

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Maven (multi-module), Spring Boot 4.1 (web layer only) |
| Database | PostgreSQL 16 with `JdbcClient`; one schema per module, migrated with Flyway |
| File storage | Cloudflare R2 (S3-compatible), with time-limited signed links |
| Payments | MTN and Airtel Mobile Money (JJuma or Flutterwave) and Visa or Mastercard (JJuma), behind one provider interface |
| Email | Brevo's HTTP API |
| Web | HTML, Tailwind CSS and plain JavaScript modules, with no build step |
| Android | A Trusted Web Activity that opens the web app full screen (about 550 KB) |
| Testing | JUnit 6, AssertJ, Testcontainers, and `node --test` with a fake DOM |
| CI/CD | GitHub Actions; automatic deploys on every merge to `main` |
| Hosting | Render (API and web app, Docker), Vercel (second web address), Neon (PostgreSQL) |

## Architecture

### System

```mermaid
flowchart LR
    Browser([Browser]) -->|HTTPS| API["Render<br/>web app + Spring Boot API"]
    App([Android app]) -->|HTTPS| API
    Browser -.->|"second address"| Vercel["Vercel<br/>web app"]
    Vercel -.->|"/api/*"| API
    API --> DB[("Neon<br/>PostgreSQL")]
    API -->|signs links| R2[("Cloudflare R2<br/>files")]
    Browser -->|"upload / download<br/>with signed links"| R2
    API -->|"start and verify payments"| Pay["Payment provider<br/>(JJuma or Flutterwave)"]
    API -->|"reset emails"| Mail["Brevo<br/>email"]
```

### Backend

The backend is a **modular monolith** built with Domain-Driven Design and Clean Architecture.

- **One module per business area.** Each is a Maven module with the same layers: `api`, `domain`, `application` and `infrastructure`.
- **Modules only use each other's `api` packages.** The dependencies form no cycles.
- **The business modules are plain Java.** Spring Boot lives only in the two outer modules, `rest-api` and `bootstrap`.
- **Business rules depend on interfaces (ports)**, with in-memory and PostgreSQL adapters for each.
- **Each HTTP request runs in one database transaction.**

The web app mirrors the same modules and layers (`application`, `infrastructure`, `ui`). See [docs/architecture.md](docs/architecture.md) for the module dependency graph, the dependency metrics and the design decisions.

## Key design decisions

| Decision | Why | Trade-off |
|---|---|---|
| Modular monolith, not microservices | One deployable and one database for a small team, with module boundaries enforced by tests so a module can be split out later | The whole system scales as one unit |
| Framework-free business modules | Rules are tested in milliseconds without a container, and Spring can be replaced without touching them | Wiring is written by hand in `bootstrap` |
| Explicit SQL with `JdbcClient`, one schema per module | Every query is visible and reviewed, and no module can read another module's tables | More code than an ORM for simple reads |
| Plain JavaScript modules, no build step | Fast on low-end phones and slow networks, with nothing to compile; still layered and tested | No framework conveniences |
| Android as a Trusted Web Activity | One codebase for web and Android, an app of about 550 KB, and every web change reaches the app at once | Needs Chrome on the phone, and no native iPhone app |
| Files in object storage behind signed links | The SRS forbids files in the database, and large files never pass through the API | Depends on the storage provider's availability |
| Email through an HTTP API | The hosting plan blocks outgoing SMTP; the email leaves after the response, so its timing reveals nothing | Depends on one email provider |

## Project structure

```
.
├── shared-kernel    shared types: IDs, roles, money, events, audit and errors
├── curriculum       education levels, subjects and topics
├── entitlements     who may open which premium resource
├── accounts         registration, sign-in, sessions, profiles, roles, password reset and retention
├── content          lessons, materials, papers and guides; review, publication and search
├── commerce         purchases, payment verification, history, refunds and sales reports
├── learning         history, resume position, progress, saved items and the dashboard
├── support          help requests, guide-error reports and feedback
├── notifications    inbox, preferences and announcements
├── rest-api         HTTP endpoints
├── bootstrap        wiring, start-up, and end-to-end and architecture tests
├── frontend         the web app (not a Maven module)
├── android          the Android app, built on GitHub
├── docs             architecture, traceability, decisions and testing
├── Dockerfile       container image for the API and the web app
└── render.yaml      Render blueprint
```

Every backend module has the same layout:

```
com.learningplatform.<module>
├── api              the only package other modules may use
├── domain           entities and value objects with the business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory and PostgreSQL implementations of the ports
```

## Getting started

### Prerequisites

- JDK 21
- Maven 3.8+
- Node.js 18+
- Docker (for the local database and the PostgreSQL tests)

### 1. Clone the repository

```bash
git clone https://github.com/KJoelMubuuke/RONSM.git
cd RONSM
```

### 2. Start a database

```bash
docker run -d --name ronsm-db \
  -e POSTGRES_USER=ronsm -e POSTGRES_DB=ronsm -e POSTGRES_PASSWORD='choose-a-password' \
  -p 127.0.0.1:5432:5432 -v ronsm-data:/var/lib/postgresql/data postgres:16-alpine
```

The API creates and migrates its tables itself at start-up.

### 3. Start the API

```bash
mvn -DskipTests package
SPRING_DATASOURCE_PASSWORD='choose-a-password' \
PLATFORM_SETUP_ADMINISTRATOR_CONTACT=admin@example.com \
PLATFORM_SETUP_ADMINISTRATOR_PASSWORD='a-strong-password' \
java -jar bootstrap/target/bootstrap-0.1.0-SNAPSHOT.jar
```

The API runs on http://localhost:8080. On the first start it creates the administrator and seeds the curriculum: S1–S6 and four subjects.

### 4. Start the web app

```bash
cd frontend
npm start        # http://localhost:3000
```

The development server serves the screens and forwards `/api` requests to the API.

### 5. Sign in

- **Students:** register on the student login page that `/` opens.
- **Administrators:** sign in at `/accounts/pages/admin-login/AdminLogin.html` with the administrator account from step 3.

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
| `PLATFORM_PAYMENTS_MODE` | no | `test` turns on the test payment provider, in which no money moves; `flutterwave` takes real MTN and Airtel Mobile Money; `jjuma` takes real Mobile Money and cards |
| `PLATFORM_FLUTTERWAVE_SECRET_KEY` | with `flutterwave` | Flutterwave secret key |
| `PLATFORM_JJUMA_SECRET_KEY` | with `jjuma` | JJuma secret key |
| `PLATFORM_WEB_URL` | with a payment provider or email | The web app's address, where the payment provider sends the student back and where reset emails link to |
| `PLATFORM_EMAIL_API_KEY` | no | A Brevo API key. With it, password-reset codes are emailed; without it they are never sent |
| `PLATFORM_EMAIL_SENDER` | with `PLATFORM_EMAIL_API_KEY` | The address emails come from; it must be verified in Brevo |
| `PLATFORM_EMAIL_SENDER_NAME` | no | The name emails come from, `RONSM` unless set |

Without the storage variables the API still runs, but uploading and opening files answers `503`.

## Testing

```bash
mvn test                      # every backend module
mvn -pl commerce -am test     # one module and the modules it depends on
cd frontend && npm test       # the web app
```

| Level | What it checks | How |
|---|---|---|
| Domain and use cases | Business rules | In memory, in milliseconds |
| Infrastructure | PostgreSQL repositories and migrations | Against a real database (Testcontainers) |
| HTTP | Every endpoint: status codes, roles and error bodies | Against the running server |
| End-to-end | Whole journeys, such as buying a guide and opening it, or erasing an account | Through the assembled platform |
| Architecture | Module boundaries and the dependency rule | Over the source code |
| Web | Use cases, API adapters and screen behaviour | `node --test` with a fake DOM |
| Android | The app, the site and the build agree on the address, package and signing key | `node --test` and the Gradle build |

Tests are named as sentences that state the rule, for example `anAccountIsErasedThirtyDaysAfterItsDeletionWasRequested`. The approach is described in [docs/TDD.md](docs/TDD.md).

## API quick start

Bodies are JSON, and errors are RFC 9457 problem details. After signing in, send the token on every request as `Authorization: Bearer <token>`.

```bash
# Is the API up?
curl https://ronsm.org/api/health

# Classes (public)
curl https://ronsm.org/api/curriculum/levels

# Sign in locally and use the token
curl -X POST http://localhost:8080/api/auth/sign-in \
  -H 'Content-Type: application/json' \
  -d '{"contact":"admin@example.com","password":"a-strong-password"}'
curl http://localhost:8080/api/auth/session -H 'Authorization: Bearer <token>'
```

| Status | Meaning |
|---|---|
| `400` | A field is missing or invalid; `detail` names it |
| `401` | No valid session, or wrong credentials |
| `403` | Signed in, but the role is not allowed |
| `404` | Not found, or hidden from this user |
| `409` | Clashes with existing data, or the current state does not allow it |
| `429` | Too many attempts; try again later |

Every endpoint, with who may call it, its request, its response and its SRS reference, is in [rest-api/README.md](rest-api/README.md).

## Deployment

| Part | Host | Configuration |
|---|---|---|
| API and web app | Render (Docker), at https://ronsm.org | [render.yaml](render.yaml) and [Dockerfile](Dockerfile); health check at `/api/health`. The domain's DNS is on Cloudflare |
| Web app, second address | Vercel | [frontend/vercel.json](frontend/vercel.json); `/api` is forwarded to the API |
| Database | Neon PostgreSQL | address set with `SPRING_DATASOURCE_URL` |
| Files | Cloudflare R2 | the `PLATFORM_STORAGE_*` variables; CORS allows the web app's origin |

Every merge into `main` deploys the API and the web app automatically, and an uptime monitor checks the health endpoint.

### Android app

The app in [android/](android/) opens https://ronsm.org full screen, without a browser bar (a Trusted Web Activity, decision A-51). It has no screens of its own, so it is about 550 KB and needs no update when the web app changes.

- **Build:** every change under `android/` merged into `main` builds it on GitHub ([android.yml](.github/workflows/android.yml)). No Android tools are needed on a computer.
- **Download:** open the latest run of the Android app workflow, then Artifacts → `ronsm-android`. The `.apk` installs on a phone; the `.aab` is for Google Play.
- **Signing:** builds on `main` are signed with the project's key, kept only in the repository's encrypted secrets. Builds from forks are unsigned. The key's public fingerprint is in [assetlinks.json](frontend/src/.well-known/assetlinks.json), which the server publishes so Android trusts the app.
- **Requirements:** Android 7 or later, with Chrome or another browser that supports Trusted Web Activities.

## Documentation

| Document | Contents |
|---|---|
| [rest-api/README.md](rest-api/README.md) | Every endpoint, with who may call it, request, response and status codes |
| [docs/architecture.md](docs/architecture.md) | Modules, layers, dependencies, storage and transactions |
| [docs/traceability.md](docs/traceability.md) | Each SRS requirement (FR-001 to FR-072) mapped to code and tests |
| [docs/assumptions.md](docs/assumptions.md) | Decisions the SRS leaves open, each with its reason and test |
| [docs/TDD.md](docs/TDD.md) | The test-driven approach and the red and green log |
| [frontend/README.md](frontend/README.md) | How the web app is built, run and tested |
| [frontend/docs/screens.md](frontend/docs/screens.md) | All 70 screens with their SRS references |

Each module also has its own `README.md`.

## Contributing

Issues and pull requests are welcome. A change is ready to merge when:

1. **It started with a failing test**, committed before the code that makes it pass.
2. **It keeps to the architecture.** Modules use only each other's `api` packages, and the domain stays free of frameworks and I/O. The architecture tests check this.
3. **It is traced.** It names the SRS requirement it implements, and any decision the SRS leaves open is recorded in [docs/assumptions.md](docs/assumptions.md).
4. **Its commits use the prefixes** `test:`, `feat:`, `fix:`, `refactor:` and `docs:`.
5. **Every check passes:** backend, web and, for `android/`, the Android build. A maintainer approves the first run for new contributors.

Fork the repository, branch from `main` and open a pull request. Never commit keys, passwords or `.env` files: settings belong in environment variables.

## Security

Report vulnerabilities privately through **Security → Report a vulnerability**, not in a public issue. [SECURITY.md](SECURITY.md) describes the scope and how the system is protected.

## Status and roadmap

| Area | Status |
|---|---|
| Web app (70 screens) and REST API | ✅ Complete and deployed |
| Account security and privacy | ✅ Rate limits, password reset by email, 30-day deletion grace, two-year retention |
| Android app | ✅ Built and signed on GitHub; not on Google Play yet |
| Payments | ✅ JJuma and Flutterwave built; live once a provider approves the account |
| Push notifications | ⏳ In-app inbox works; delivery to phones awaits a push service |
| Password reset by SMS | ⏳ Planned; email works today |
| iPhone | ⏳ The web app can be added to the home screen from Safari; no native app |

## License

This repository does not include an open-source license, so all rights are reserved by the author. You may read the code and fork it on GitHub, but you may not copy, modify, host or sell it without written permission.

For permission or other questions, write to ronsmm.edu@gmail.com.

---

<div align="center">

Built by [KJoelMubuuke](https://github.com/KJoelMubuuke)

</div>
