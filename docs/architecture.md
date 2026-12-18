# Architecture

The backend is a **modular monolith**: one deployable application split into modules, one per area of the
business (a DDD *bounded context*). The modules depend on each other only through small, deliberate APIs.
Each module is a Maven module, so the compiler and the build enforce the boundaries, and tests check them
too ([ArchitectureTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/ArchitectureTest.java),
[DependencyStabilityTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/DependencyStabilityTest.java)).

The business modules are plain Java 21. Spring Boot appears only in the two outer modules: `rest-api` (HTTP)
and `bootstrap` (startup). Frameworks and databases therefore stay out of the domain and the use cases, and
are added as adapters (see [Extending](#extending-the-system)).

## 1. Modules

| Module | Responsibility | SRS | Main entry points |
|---|---|---|---|
| `shared-kernel` | Value types every module agrees on: `UserId`, `Role`, `Actor`, `Money`, `ResourceRef`, `DomainEvent`, `AuditTrail`, the error types | 4, 7.3 | — |
| `curriculum` | Education levels, subjects and topics | 5, FR-027, 6.10 | `CurriculumService` |
| `entitlements` | Who may open which premium resource, kept separately from purchases | 10.3, FR-047, FR-070 | `EntitlementService` |
| `accounts` | Registration, sign-in, sessions, password reset, profile, roles, deletion requests | 6.1 | `AuthenticationService`, `ProfileService` |
| `content` | Lessons, academic materials, question papers, premium guides. Covers their review and publication lifecycle, premium access checks, search and discovery. | 6.2–6.6, 6.10, 14.2 | `ContentAuthoringService`, `PublicationService`, `ContentAccessService`, `ContentQueryService` |
| `commerce` | Purchases, server-side payment verification, retries, transaction history, refunds, sales reports | 6.8, 12 | `PurchaseService`, `TransactionAdminService` |
| `learning` | Viewing history, resume position, completion, saved resources, dashboard, usage reports | 6.7 | `ProgressService`, `LibraryService`, `DashboardService`, `UsageReportService` |
| `support` | Guide-error reports, payment problems, feedback | FR-052, FR-071, 4.3 | `SupportService` |
| `notifications` | Inbox, push delivery, promotional opt-in, announcements, and reactions to other modules' events | 6.9 | `NotificationService`, `NotificationEventHandlers` |
| `rest-api` | HTTP adapter: controllers, JSON shapes, the exception-to-status table, and turning a bearer token into the `Actor`. Calls application services only. | 7.3, 9, 15 | `RestApiConfiguration`, `AuthController`, `ProfileController`, `UserAdminController` |
| `bootstrap` | Composition root: wires every module with its adapters, connects the events, and starts the system as a Spring Boot application. Also holds the end-to-end, HTTP and architecture tests. | 9 | `Platform`, `LearningPlatformApplication` |

### Module dependencies

Arrows point from a module to a module it uses. Every arrow points **towards more stable** modules, and
there are no cycles.

```mermaid
graph TD
    bootstrap --> restapi & notifications & learning & support & commerce & accounts & content & entitlements & curriculum & sharedkernel
    restapi --> accounts & curriculum & content & commerce & learning & support & notifications & sharedkernel
    notifications --> accounts & commerce & content & entitlements & sharedkernel
    learning --> content & entitlements & sharedkernel
    support --> content & sharedkernel
    commerce --> content & entitlements & sharedkernel
    content --> curriculum & entitlements & sharedkernel
    accounts --> curriculum & sharedkernel
    curriculum --> sharedkernel
    entitlements --> sharedkernel
    sharedkernel[shared-kernel]
    restapi[rest-api]
```

Why Entitlements is its own module: Content must check "has this student paid?", and Commerce must ask
Content for prices. If Content asked Commerce directly, the two would depend on each other in a cycle.
SRS 10.3 already separates purchases from entitlements, and a separate module breaks the cycle: Commerce
grants entitlements, and Content reads them.

## 2. Inside a module (Clean Architecture)

Every module has the same layout, so once you know one you know them all:

```
com.learningplatform.<module>
├── api              what other modules may use: query interfaces, IDs, events, read-only views
├── domain           entities and value objects with the business rules (no framework, no I/O)
├── application      use cases ("services"), commands and views
│   └── port         interfaces the use cases need: repositories, gateways, senders
└── infrastructure   adapters that implement the ports (in memory and PostgreSQL)
```

The **dependency rule** is that source code points inwards only:

```
infrastructure ──► application ──► domain
                        │             │
                        └──► api ◄────┘
```

- **domain** knows nothing about use cases, storage or other layers. Example:
  [Purchase](../commerce/src/main/java/com/learningplatform/commerce/domain/Purchase.java) enforces
  the payment-status rules and nothing else.
- **application** coordinates the domain and talks to the outside world only through **ports**. Example:
  [PurchaseService](../commerce/src/main/java/com/learningplatform/commerce/application/PurchaseService.java)
  uses `PaymentGateway` without knowing which provider is behind it.
- **infrastructure** implements ports: PostgreSQL repositories (`Jdbc…`), in-memory repositories (`InMemory…`,
  used by the fast tests), PBKDF2 hashing, a fake payment gateway and a recording push sender. Only this layer
  uses Spring JDBC.
- **api** is the module's public face. Other modules may import *only* these packages.

Where each kind of rule lives:

| Rule type | Layer | Example |
|---|---|---|
| State rules: "can this change happen now?" | domain | "A purchase cannot complete without a recorded payment" |
| Permission rules: "may this person do it?" | application | "Only administrators publish", "only the buyer submits a payment" |
| Rules across modules | application | "Only published premium resources can be bought" |

### The outer layer: HTTP and startup

Two modules sit outside the business modules:

- **rest-api** turns HTTP into use-case calls. A controller reads the JSON, checks that the required fields
  are there, calls one application service and turns the result into JSON. It may use other modules' `api`
  and `application` packages, never their `domain`, ports or adapters
  (`ArchitectureTest.theRestApiCallsUseCasesOnly`). A parameter of type `Actor` means "signed-in users only":
  `SignedInActorResolver` reads the bearer token and calls `AuthenticationService.authenticate`.
- **bootstrap** builds everything. `Platform` creates every service with its adapters, `PlatformConfiguration`
  hands those services to Spring, and `LearningPlatformApplication` starts the web server.

```
HTTP request ──► rest-api controller ──► application service ──► domain
                                              │
                                              └──► port ◄── infrastructure adapter (chosen in Platform)
```

### The web screens (frontend)

`frontend/` holds the web screens. It is not a Maven module: plain HTML and JavaScript modules, tested with
`node --test`, with no packages. It follows the same rules as the backend:

- **One folder per business module** (`frontend/src/accounts`, `content`, `commerce`, …) plus `shared/`. No
  module imports another.
- **The same layers inside a module.** `application/` holds the use cases. They take their ports (the module's
  API adapter, the session store) as parameters and never touch the browser or HTTP. `infrastructure/` holds the
  adapter for the module's REST endpoints, built on the one HTTP client in `shared/http.js`. `ui/` binds the
  screens to the use cases. `pages/` holds the module's screens.
- **One composition root per module** (`accounts/ui/accounts.js`) joins the use cases to the browser.
- **Tested the same way.** Use cases run against fakes, and screen binders against a small fake DOM.
  `frontend/test/architecture.test.js` checks the dependency rules, as `ArchitectureTest` does here.

`frontend/server.js` serves the screens and passes `/api/…` to the REST API, so the API needs no CORS settings.
See [frontend/README.md](../frontend/README.md).

### Storage: PostgreSQL

Data is kept in PostgreSQL, so nothing is lost when the server restarts (SRS 7.3).

- **One schema per module**: `platform` (the audit trail), `curriculum`, `entitlements`, `accounts`,
  `content`, `commerce`, `learning`, `support` and `notifications`. A module's tables are its own business,
  just like its code.
- **No foreign keys between schemas.** Modules refer to each other's records by id only, as their code does
  (Commerce stores a resource's type and id, never a link into Content's table). Inside one schema, keys are
  used normally (a topic belongs to a subject).
- **Migrations live with the module**: `<module>/src/main/resources/db/migration/<schema>/V1__….sql`.
  [DatabaseMigrations](../bootstrap/src/main/java/com/learningplatform/bootstrap/DatabaseMigrations.java) runs
  Flyway once per schema at start-up, each with its own history table. To change a table, add `V2__….sql`;
  never edit a migration that has already run.
- **Reading back an object.** Each adapter rebuilds domain objects with the class's `restore(...)` factory. It
  goes through the normal constructor, so the usual checks apply, and it refuses a stored state the rules could
  never produce (for example, a completed purchase without a transaction reference).
- **The database guards the rules that a race could break**: one account per email or phone (unique
  `contact`, A-13), one purchase per payment (unique `transaction_reference`, FR-070), one grant per purchase
  (entitlements keyed by purchase).
- **Times** are stored as `timestamptz` in UTC. PostgreSQL keeps microseconds, so the application clock ticks
  in microseconds and a time read back equals the time saved.
- [Storage](../bootstrap/src/main/java/com/learningplatform/bootstrap/Storage.java) holds every store and has
  two versions: `Storage.postgres(dataSource)` for the running system and `Storage.inMemory()` for the fast
  journey tests. `Platform.create(clock, hasher, storage)` builds the same platform on either.

**One request, one transaction.** Every REST controller is `@Transactional`
(`ArchitectureTest.everyControllerRunsEachRequestInOneTransaction`). A request that fails part-way keeps none
of its changes, so, for example, a completed purchase is never stored without its entitlement. Event handlers
run inside the same transaction, because the event bus is synchronous. First-run setup (`PlatformSetup`) is
also one transaction, and it does nothing once an administrator exists.

## 3. How modules talk to each other

There are two mechanisms. Both keep the dependency direction one way.

**1. Synchronous calls through `api` interfaces.** The caller depends on an interface, never on the class
behind it (Dependency Inversion):

| Interface | Provided by | Used by |
|---|---|---|
| `CurriculumCatalog` | curriculum | accounts (profile choices), content (classification) |
| `EntitlementQueries` | entitlements | content (premium access), commerce, learning (library), notifications |
| `EntitlementGrants` | entitlements | commerce (grant after payment, revoke after refund) |
| `ContentCatalog` | content | commerce (price, status), learning, support, notifications |

`EntitlementQueries` and `EntitlementGrants` are separate (Interface Segregation), so a module that only
reads access cannot grant it.

**2. Domain events**, for "something happened; whoever cares may react". The publisher does not know
who listens. All subscriptions are listed together in
[Platform.java](../bootstrap/src/main/java/com/learningplatform/bootstrap/Platform.java):

| Event | Published by | Handled by | Why |
|---|---|---|---|
| `UserRegistered` | accounts | notifications | default preferences; receive announcements |
| `PasswordChanged` | accounts | notifications | account-security alert (6.9) |
| `ResourcePublished` | content | notifications | new-content alert to users who opted in (6.9) |
| `ResourceArchived` | content | notifications | tell buyers about the change (6.9) |
| `ResourceAccessed` | content | learning | viewing history (FR-059, FR-060) |
| `PurchaseCompleted` | commerce | notifications | purchase confirmation (FR-067) |

The [InMemoryEventBus](../bootstrap/src/main/java/com/learningplatform/bootstrap/InMemoryEventBus.java)
delivers events **synchronously**. A handler runs inside the call that published the event, and so inside the
same database transaction. One stack trace shows the whole chain and no event is lost silently. A broker or outbox can replace it later without
changing any module.

## 4. Component principles

These are the package and component principles from *Clean Architecture* (R. C. Martin), applied to the
Maven modules.

### Cohesion: what goes into a module

| Principle | How it is applied |
|---|---|
| **REP** (Reuse/Release Equivalence) | Each module is a versioned Maven artifact with its own `pom.xml`, so it is released and reused as a unit. |
| **CCP** (Common Closure) | Code that changes for the same reason sits together. A change to payment rules touches `commerce` only. A change to the review workflow touches `content` only. |
| **CRP** (Common Reuse) | A module does not force unused code on its users. Other modules see only the small `api` package (for example, Commerce uses 3 types from Content), never Content's domain. |

### Coupling: how modules depend on each other

| Principle | How it is applied | Checked by |
|---|---|---|
| **ADP** (Acyclic Dependencies) | No cycles. Maven refuses them, and a test explains any that appear. | `DependencyStabilityTest.thereAreNoDependencyCycles` |
| **SDP** (Stable Dependencies) | Every dependency points to a module that is at least as stable. | `DependencyStabilityTest.dependenciesPointTowardsMoreStableModules` |
| **SAP** (Stable Abstractions) | The stable modules that others call expose **interfaces** (`CurriculumCatalog`, `EntitlementQueries`, `EntitlementGrants`, `ContentCatalog`), so callers depend on abstractions. | design review (see the note below) |

Instability `I = Ce / (Ca + Ce)`, where:

- **Ce** (efferent coupling) is the number of modules this one uses;
- **Ca** (afferent coupling) is the number of modules that use this one;
- I = 0 means maximally stable, and I = 1 means maximally unstable.

| Module | Ca | Ce | I |
|---|---|---|---|
| shared-kernel | 10 | 0 | 0.00 |
| entitlements | 5 | 1 | 0.17 |
| curriculum | 4 | 1 | 0.20 |
| content | 6 | 3 | 0.33 |
| accounts | 3 | 2 | 0.40 |
| commerce | 3 | 3 | 0.50 |
| learning | 2 | 3 | 0.60 |
| support | 2 | 2 | 0.50 |
| notifications | 2 | 5 | 0.71 |
| rest-api | 1 | 8 | 0.89 |
| bootstrap | 0 | 10 | 1.00 |

`rest-api` grows less stable as it gains endpoints for more modules, which is right for an adapter: it
changes whenever the API does, and only bootstrap depends on it.

A note on SAP: the shared kernel is maximally stable (I = 0) but mostly concrete (records such as `Money`
and `UserId`). That puts it in what Martin calls the "zone of pain", a module that is hard to change. This is
accepted on purpose: these are small immutable value types that almost never change, which is what a
shared kernel in DDD should be. Keep it small; anything that changes often belongs in a module.

## 5. SOLID in the code

| Principle | Where to see it |
|---|---|
| **S**ingle Responsibility | The Content services are split by reason to change: `ContentAuthoringService` (uploading), `PublicationService` (review), `ContentAccessService` (who may open what), `ContentQueryService` (search). |
| **O**pen/Closed | A new resource type extends `Resource` and inherits the whole review lifecycle unchanged. A new payment provider is one adapter plus one entry in `PaymentProviderCatalogue`; `PaymentProviders`, the checkouts, the purchases and the web app stay as they are. |
| **L**iskov Substitution | Every `Resource` subtype keeps the base workflow's contract. The workflow methods are `final`, so subtypes cannot break them. |
| **I**nterface Segregation | `EntitlementQueries` vs `EntitlementGrants`; `MobileMoneyProvider` vs `CardProvider`, so a provider implements only the methods it takes; small ports such as `TokenGenerator` and `PushSender`. |
| **D**ependency Inversion | Use cases depend on ports, which adapters implement. `Platform` is the only place that chooses the adapters. |

## 6. Errors

Use cases signal failures with a small, fixed set of exceptions. The REST layer maps each one to one HTTP
status in one place,
[ApiExceptionHandler](../rest-api/src/main/java/com/learningplatform/restapi/http/ApiExceptionHandler.java).
Every error body is an RFC 9457 problem detail: `{type, title, status, detail, instance}`.

| Exception | Meaning | HTTP status |
|---|---|---|
| `IllegalArgumentException` | the input is invalid (blank title, negative price) | 400 Bad Request |
| `AccessDeniedException` | the actor may not do this (wrong role, not the owner, unpaid premium content) | 401 Unauthorized if the request has no valid session or the credentials are wrong; 403 Forbidden once the token was accepted |
| `NotFoundException` | no such thing, *or* it is hidden from this actor (drafts, A-19) | 404 Not Found |
| `IllegalStateException` | the action breaks a rule in the current state (publish before approval) | 409 Conflict |
| `ConflictException` | the request clashes with existing data (duplicate email, payment still pending) | 409 Conflict |

Messages name the thing and its state, for example `Purchase 3f2a… cannot move from INITIATED to REFUNDED`,
so a log line alone usually explains the failure.

## 7. Debugging guide

- **Start from a journey test.** The tests in `bootstrap/src/test` run whole SRS scenarios through the real
  wiring. Set a breakpoint in one and step into the services.
- **See every event**: `platform.events().published()` lists the events in order.
- **See every administrative action**: `platform.audit().entries()`.
- **See what users were told**: `platform.notifications().inbox(actor)`, `platform.push().sent()`, and
  `platform.messages().sent()` for password-reset codes.
- **See what the payment provider was asked**: `FakePaymentGateway.checks(reference)`.
- **Find the rule behind a behaviour**: search for its SRS id (`FR-070`) or assumption id (`A-22`).
  Tests and code carry the same ids.
- **Find where a rule lives**: state rules are in `domain`, permissions in `application` (see section 2).
- **Call the API by hand**: start the jar (see the README) and use `curl`. An error's `detail` says what was
  wrong, and its status follows the table in section 6.
- **A build fails on files that exist** ("package … does not exist", "cannot access …") right after `target/`
  was deleted: VS Code's Java extension compiles into the same `target/` folders at the same time. Run the
  build again, or build from a copy of the project.

## 8. Extending the system

| To add… | Do this | What does not change |
|---|---|---|
| A table or column | Write the storage test first in `bootstrap/src/test/.../storage`, then add `V2__….sql` in the module's `db/migration/<schema>` folder and update its `Jdbc…` adapter. | domain, application, tests of both |
| A Mobile Money provider | Write its adapter test first (a fake `Transport`, as in `FlutterwaveGatewayTest`). Then implement `MobileMoneyProvider` in `bootstrap` (`prefix`, `newReference`, `start`, `check`) and add one entry to `PaymentProviderCatalogue`: its `PLATFORM_PAYMENTS_MODE` name, its reference prefix, its methods and how it connects from its settings. Document its settings in the README. | `PaymentProviders`, `MobileMoneyCheckout`, `PurchaseService`, the web app |
| A card provider | As above, but implement `CardProvider` (`startCheckout` opens the provider's secure card page) and list `CARD` among its methods. A provider that also takes Mobile Money implements both interfaces, as `JjumaGateway` does. Both `start` and `startCheckout` answer the reference the purchase keeps: the one given, or the provider's own id when it looks payments up by that. | `PaymentProviders`, `CardCheckout`, `PurchaseService`, the web app |
| Another kind of payment provider | Implement `PaymentGateway` (Google Play, App Store). | `PurchaseService` and all of its rules |
| REST endpoints for another module | Expose its service as a bean in `PlatformConfiguration`, add a controller under `rest-api/.../restapi/<module>`, and add the module to `rest-api/pom.xml`. Write the HTTP test first in `bootstrap/src/test/.../http`. Errors map by themselves (section 6). | the module itself |
| Push notifications | Implement `PushSender` with Firebase Cloud Messaging (SRS 9.2). | notifications rules |
| A new resource type | Extend `Resource`, add a `ResourceType`, extend `Summaries`. | the review workflow and access rules |
