<div align="center">

# RONSM Academic Learning Platform

**Recorded lessons, study materials, free past papers and premium worked solutions for secondary-school students (S1–S6).**

[![Tests](https://github.com/KJoelMubuuke/RONSM/actions/workflows/tests.yml/badge.svg)](https://github.com/KJoelMubuuke/RONSM/actions/workflows/tests.yml)
[![Android app](https://github.com/KJoelMubuuke/RONSM/actions/workflows/android.yml/badge.svg)](https://github.com/KJoelMubuuke/RONSM/actions/workflows/android.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-336791?logo=postgresql&logoColor=white)
![JavaScript](https://img.shields.io/badge/JavaScript-ES%20modules-F7DF1E?logo=javascript&logoColor=black)
![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-3-06B6D4?logo=tailwindcss&logoColor=white)

[**Live web app**](https://ronsm-api.onrender.com) ·
[Android app](#android-app) ·
[API reference](rest-api/README.md) ·
[Architecture](docs/architecture.md) ·
[Security](SECURITY.md)

</div>

---

## Table of contents

- [About](#about)
- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Project structure](#project-structure)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [Running the tests](#running-the-tests)
- [API quick start](#api-quick-start)
- [Deployment](#deployment)
- [Documentation](#documentation)
- [Contributing](#contributing)
- [Security](#security)
- [Project status](#project-status)
- [License](#license)

## About

RONSM is a full-stack learning platform built from a Software Requirements Specification (SRS). It has three
kinds of users:

- **Students** learn from lessons and materials, download free examination papers and buy premium guides.
- **Content creators** upload material and submit it for review.
- **Administrators** review, publish, price and manage everything.

Highlights:

- **70 screens**, all connected to a REST API
- **Every SRS requirement (FR-001 to FR-072) traced to code and tests** in [docs/traceability.md](docs/traceability.md)
- **Built test-first.** Business rules, PostgreSQL storage, HTTP endpoints, the web app and the architecture itself are all under test.
- **Modular monolith** with Domain-Driven Design and Clean Architecture, enforced by architecture tests
- **Payments are verified on the server** with the payment provider before any premium content opens
- **Web and Android from one codebase.** The Android app opens the same screens, so every change reaches both at once

> **Try it:** open the [live web app](https://ronsm-api.onrender.com) and register as a student. Real payments are not switched on yet, so premium guides cannot be bought on the live site.

## Features

<details open>
<summary><b>Students</b></summary>

- Register, sign in, choose a class, and manage their profile and password
- Reset a forgotten password by email, and delete their account (it is erased 30 days later unless they sign in again)
- Browse lessons, materials, question papers and premium guides by class, subject and topic
- Watch recorded lessons with resume and transcripts, and follow their learning progress
- Download free question papers; preview and buy premium guides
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
- Read the audit log and sales reports, and change platform settings

</details>

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Maven (multi-module), Spring Boot 4.1 (web layer only) |
| Database | PostgreSQL 16, one schema per module, migrations with Flyway |
| File storage | Cloudflare R2 (S3-compatible), with time-limited signed links |
| Payments | MTN and Airtel Mobile Money, and Visa or Mastercard on the provider's secure page, behind provider interfaces |
| Frontend | HTML, Tailwind CSS and plain JavaScript modules, with no build step |
| Testing | JUnit 6, Testcontainers (PostgreSQL), and `node --test` for the frontend |
| Email | Brevo's HTTP API, for password-reset and account messages |
| Android | A Trusted Web Activity that opens the web app full screen (about 550 KB) |
| CI/CD | GitHub Actions; automatic deploys to Render and Vercel on every merge to `main` |
| Hosting | Render (API and web app, Docker), Vercel (second web address), Neon (PostgreSQL), Cloudflare R2 (files) |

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
- **Business rules depend on interfaces (ports)**, so the same rules run in memory in tests and on PostgreSQL in production.
- **Each HTTP request runs in one database transaction.**
- **Architecture tests fail the build** if a module reaches into another module's internals, or if the domain depends on infrastructure.

The frontend mirrors the same modules and layers (`application`, `infrastructure`, `ui`).

See [docs/architecture.md](docs/architecture.md) for the module dependency graph, the dependency metrics and the design decisions.

## Project structure

```
.
├── shared-kernel    shared types: IDs, roles, money, events, audit and errors
├── curriculum       education levels, subjects and topics
├── entitlements     who may open which premium resource
├── accounts         registration, sign-in, sessions, profiles, roles and password reset
├── content          lessons, materials, papers and guides; review, publication and search
├── commerce         purchases, payment verification, history, refunds and sales reports
├── learning         history, resume position, progress, saved items and the dashboard
├── support          help requests, guide-error reports and feedback
├── notifications    inbox, preferences and announcements
├── rest-api         HTTP endpoints
├── bootstrap        wiring, start-up, and end-to-end and architecture tests
├── frontend         the web app (not a Maven module)
├── android          the Android app, built on GitHub
├── docs             architecture, traceability, assumptions and testing
├── Dockerfile       API container image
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

The API runs on http://localhost:8080. On the first start it creates the administrator and seeds the
curriculum: S1–S6 and four subjects.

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
| `PLATFORM_FLUTTERWAVE_SECRET_KEY` | with `flutterwave` | Flutterwave secret key (`FLWSECK_TEST-…` for testing, `FLWSECK-…` live) |
| `PLATFORM_JJUMA_SECRET_KEY` | with `jjuma` | JJuma secret key (`bp_test_sec_…` for testing, `bp_live_sec_…` live) |
| `PLATFORM_WEB_URL` | with a payment provider | The web app's address, where the payment provider sends the student back, and where a password-reset email links to |
| `PLATFORM_EMAIL_API_KEY` | no | A Brevo API key (`xkeysib-…`). With it, password-reset codes are emailed (A-49); without it they are never sent |
| `PLATFORM_EMAIL_SENDER` | with `PLATFORM_EMAIL_API_KEY` | The address emails come from; it must be verified in Brevo (Senders) |
| `PLATFORM_EMAIL_SENDER_NAME` | no | The name emails come from, `RONSM` unless set |

Without the storage variables the API still runs, but uploading and opening files answers `503`.

## Running the tests

```bash
mvn test                      # every backend module
mvn -pl commerce -am test     # one module and the modules it depends on
cd frontend && npm test       # the web app
```

| Suite | What it checks |
|---|---|
| Domain and application | Business rules, in memory |
| Infrastructure | PostgreSQL repositories, against a real database (Testcontainers) |
| HTTP | Every endpoint, against the running server |
| End-to-end | Whole journeys, such as buying a premium guide and opening it |
| Architecture | Module boundaries and the dependency rule |
| Frontend | Use cases, API adapters and screen bindings, with `node --test` |

GitHub Actions runs every test on each push and pull request, and keeps the built API jar as an artifact.
The test-driven approach is in [docs/TDD.md](docs/TDD.md).

## API quick start

Bodies are JSON, and errors are RFC 9457 problem details. After signing in, send the token on every request
as `Authorization: Bearer <token>`.

```bash
# Is the API up?
curl https://ronsm-api.onrender.com/api/health

# Classes (public)
curl https://ronsm-api.onrender.com/api/curriculum/levels

# Sign in and use the token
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

Every endpoint, with who may call it, its request, its response and its SRS reference, is in [rest-api/README.md](rest-api/README.md).

## Deployment

| Part | Host | Configuration |
|---|---|---|
| API | Render (Docker) | [render.yaml](render.yaml) and [Dockerfile](Dockerfile); health check at `/api/health` |
| Web app | Render, with the API | the [Dockerfile](Dockerfile) copies `frontend/src` into the image, and `PLATFORM_WEB_FILES` names the folder |
| Web app, second address | Vercel | [frontend/vercel.json](frontend/vercel.json); `/api` is forwarded to the API. Airtel Uganda blocks `*.vercel.app` (A-46) |
| Database | Neon PostgreSQL | address set with `SPRING_DATASOURCE_URL` |
| Files | Cloudflare R2 | the `PLATFORM_STORAGE_*` variables; CORS allows the web app's origin |

Every merge into `main` deploys the API and the web app automatically.

### Android app

The app in [android/](android/) opens https://ronsm-api.onrender.com full screen, without a browser bar (a Trusted Web Activity, A-51). It has no screens of its own, so it is about 1 MB and never needs an update when the web app changes.

- **Build:** every change under `android/` merged into `main` builds it on GitHub ([android.yml](.github/workflows/android.yml)); it can also be started by hand under Actions → Android app → Run workflow. No Android tools are needed on a computer.
- **Download:** open the run, then Artifacts → `ronsm-android`. The `.apk` installs on a phone (allow "install unknown apps" once); the `.aab` is what Google Play takes.
- **Signing:** builds on `main` are signed with the project's key, which is stored only in the repository's encrypted secrets. Builds from forks are unsigned. The key's public SHA-256 fingerprint is in [frontend/src/.well-known/assetlinks.json](frontend/src/.well-known/assetlinks.json), which the server publishes so Android trusts the app.
- **Needs:** Android 7 or later with Chrome (or another browser that supports Trusted Web Activities). Without one, the site opens in a browser tab.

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

Issues and pull requests are welcome.

1. **Fork** the repository and branch from `main`.
2. **Write the failing test first**, commit it, then write the code that makes it pass.
3. **Keep to the architecture.** Modules use only each other's `api` packages, and the domain stays free of frameworks and I/O. The architecture tests check this.
4. **Trace your change.** Point to the SRS requirement it implements. Record any decision the SRS leaves open in [docs/assumptions.md](docs/assumptions.md).
5. **Use commit prefixes:** `test:`, `feat:`, `fix:`, `refactor:`, `docs:`.
6. **Open a pull request.** A maintainer approves the first CI run for new contributors; it is merged once every check (backend, frontend and, for `android/`, the Android build) passes.

Never commit keys, passwords or `.env` files: settings belong in environment variables (see [Configuration](#configuration)).

## Security

Please report vulnerabilities privately through **Security → Report a vulnerability**, not in a public issue. See [SECURITY.md](SECURITY.md) for the scope and how the system is protected.

## Project status

| Area | Status |
|---|---|
| Web app (70 screens) and REST API | ✅ Complete and deployed |
| Payments | JJuma (Mobile Money and cards) and Flutterwave (Mobile Money) are built. Real payments start once a provider's live keys are set; `PLATFORM_PAYMENTS_MODE=test` runs the built-in test provider |
| Forgot password | Emails a link through Brevo once `PLATFORM_EMAIL_API_KEY` is set. Reset by SMS is not built yet |
| Account deletion | Deleted 30 days after the request; signing in first cancels it. Student accounts unused for two years are deleted after an email warning |
| Push notifications | Notifications appear in the in-app inbox. Sending them to phones is behind the `PushSender` interface and not connected to a push service yet |
| Android app | Built on GitHub (see [Android app](#android-app)). It opens the live site full screen, so every screen and fix reaches it at once. Not on Google Play yet. iPhone: add the site to the home screen from Safari |

## License

This repository does not include an open-source license, so all rights are reserved by the author. You may read the code and fork it on GitHub, but you may not copy, modify, host or sell it without written permission.

For permission or other questions, write to ronsmm.edu@gmail.com.

---

<div align="center">

Built by [KJoelMubuuke](https://github.com/KJoelMubuuke)

</div>
