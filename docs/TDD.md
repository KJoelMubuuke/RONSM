# Test-Driven Development

Every module was built test-first. This file records how it was done, the red and green evidence per
module, and where the tests are.

## The cycle used

1. **Red.** Write the tests for one slice of a module (a few rules of the SRS) before any production code
   for that slice exists. Run them and see them fail. A test written before its class exists fails by not
   compiling, which is the first red.
2. **Green.** Write the simplest production code that makes those tests pass, then run the module's tests
   with Maven.
3. **Refactor.** Tidy names and remove duplication while the tests stay green.
4. Log the red and green results (table below), then move to the next slice.

A slice was finished only when Maven reported it green. A test was never claimed to pass without a run.

## Running the tests

```bash
mvn test                                  # every module, every test
mvn -pl commerce -am test                 # one module (and what it needs)
mvn -pl commerce -am test -Dtest='PurchaseServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

The plain-Java tests run in a few seconds, with no database, network or framework. The storage and HTTP tests
need Docker: they start PostgreSQL 16 in containers (the first run downloads the `postgres:16-alpine` image).
The HTTP tests start the real server once (a few seconds) and share it.

## How the tests are organised

Each module's tests mirror its production packages. Every test class tests one class or one use-case service.

| Kind | Where | What it uses | Example |
|---|---|---|---|
| **Domain tests** | `<module>/src/test/.../domain` | Plain objects only: no mocks, fakes or clocks. | [PurchaseTest](../commerce/src/test/java/com/learningplatform/commerce/domain/PurchaseTest.java) |
| **Use-case tests** | `<module>/src/test/.../application` | A *fixture* that wires the real service with in-memory adapters, a test clock (`MutableClock`), and small stubs for other modules' `api` interfaces. | [CommerceFixture](../commerce/src/test/java/com/learningplatform/commerce/application/CommerceFixture.java) |
| **Adapter tests** | `<module>/src/test/.../infrastructure` | The adapter on its own. | [Pbkdf2PasswordHasherTest](../accounts/src/test/java/com/learningplatform/accounts/infrastructure/Pbkdf2PasswordHasherTest.java) |
| **Storage tests** | `bootstrap/src/test/.../storage` | Each module's PostgreSQL adapters against a real PostgreSQL in Docker (`TestDatabase`, emptied before each test). What is saved must come back equal, field by field. | [PostgresCommerceStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresCommerceStorageTest.java), [PlatformRestartTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PlatformRestartTest.java) |
| **Journey tests** | `bootstrap/src/test` | The whole platform with the same wiring as production, on in-memory storage (`Platform.inMemory`), driven only through public use cases. | [PremiumGuideJourneyTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/PremiumGuideJourneyTest.java) |
| **HTTP tests** | `bootstrap/src/test/.../http` | The whole system started by Spring Boot on a random port and its own PostgreSQL container, as `java -jar` runs it, called over real HTTP with JSON through a small client (`Http`). Each test registers its own users, because the running system is shared. | [AuthenticationApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/AuthenticationApiTest.java) |
| **Architecture tests** | `bootstrap/src/test` | The source files and the poms themselves. | [ArchitectureTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/ArchitectureTest.java), [DependencyStabilityTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/DependencyStabilityTest.java) |

Conventions that make failures easy to read:

- **Test names are sentences** about behaviour, for example `aFailedPaymentGrantsNothingAndTheStudentCanRetry`.
  The catalogue below is generated from those names.
- **SRS references sit next to the test.** A trailing comment such as `// FR-070` or `// A-22` names the
  requirement or assumption ([assumptions.md](assumptions.md)) the test pins down.
- **`@Nested` groups** follow the SRS's own grouping, for example *Starting a purchase*, *Paying*, *Retrying*.
- **Time is controlled.** Services take a `java.time.Clock`, and tests pass a `MutableClock` they can move
  forward. Expiry and ordering rules are tested without waiting.
- **Test doubles are written by hand and kept small.** Examples: `StubCatalog`, `FakePaymentGateway`,
  `RecordingPushSender`, `audit::add`, `events::add`. You can step into any of them in a debugger. No
  mocking library is used.

## Red and green log

"Red" is what the tests reported before the production code for the slice existed. "Green" is the Maven
result once it did. The last row is the final run of every module together from an empty build
(`target/` folders deleted first).

| Module | Slice | Red (before production code) | Green |
|---|---|---|---|
| shared-kernel | Money, Actor | compile error: cannot find symbol Actor, Role, UserId, Money | 8 tests, 0 failures |
| curriculum | Levels, subjects, topics, CurriculumService | compile error: package `com.learningplatform.curriculum.api` does not exist | green (26 tests in the final run) |
| entitlements | Entitlement, EntitlementService | compile error: package `com.learningplatform.entitlements.infrastructure` does not exist | 10 tests, 0 failures |
| accounts | Contacts, accounts, sessions, reset codes, AuthenticationService, ProfileService, PBKDF2 | compile error: package `com.learningplatform.accounts.api` does not exist | 56 tests, 0 failures |
| content | Resource workflow (generalised from Lesson), Lesson, AcademicMaterial, QuestionPaper, PremiumGuide | compile error: package `com.learningplatform.content.api` does not exist | verified with the next slice |
| content | Authoring, publication workflow, access control, catalogue queries | compile error: ContentAuthoringService, PublicationService, ContentAccessService, ContentQueryService, ResourceSummary, InMemoryResourceRepository not found | 94 tests, 0 failures |
| commerce | Payment status machine, Purchase, verification, retries, refunds, sales report | compile error: package `com.learningplatform.commerce.api` does not exist; PaymentStatus, Purchase, FakePaymentGateway, PurchaseService, TransactionAdminService not found | 54 tests, 0 failures |
| learning | Lesson progress, access history, saved resources, purchased library, dashboard, usage report | compile error: package `com.learningplatform.learning.infrastructure` does not exist; LessonProgress, ProgressService, LibraryService, DashboardService, UsageReportService not found | 35 tests, 0 failures |
| support | Guide errors, payment problems, feedback; administrator queue and resolution | compile error: package `com.learningplatform.support.api` does not exist; SupportRequest, SupportService not found | 14 tests, 0 failures |
| notifications | Inbox, read state, opt-in new-content alerts, announcements, event-driven confirmations and alerts | compile error: package `com.learningplatform.notifications.infrastructure` does not exist; Notification, Notifier, NotificationEventHandlers, NotificationService not found | 15 tests, 0 failures |
| bootstrap | Event bus, composition root, curriculum seed, architecture rules, dependency stability, SRS journeys | compile error: Platform, InMemoryEventBus, CurriculumSeed, SeededCurriculum not found | 25 tests, 0 failures (see note) |
| rest-api | Error mapping, registration; bootstrap starts as a Spring Boot application with first-run setup | `Unable to find a @SpringBootConfiguration` (no application yet) | 6 tests, 0 failures |
| rest-api | Sign-in, session check, sign-out; a bearer token becomes the `Actor` | 6 of 6 failed: 404 | 6 tests, 0 failures |
| rest-api | Password reset | 4 of 4 failed: 404, and no code was sent | 4 tests, 0 failures |
| rest-api | My Account: profile, display name, class, subjects, deletion request | 9 of 9 failed: 404 | 9 tests, 0 failures |
| rest-api | User administration; 403 for a signed-in user without the role | 6 of 7 failed (see note) | 7 tests, 0 failures |
| bootstrap | One PostgreSQL schema per module, each with its own Flyway history | compile error: DatabaseMigrations not found | 3 tests, 0 failures |
| bootstrap | The audit trail in PostgreSQL | compile error: JdbcAuditTrail, AuditLog not found | 3 tests, 0 failures |
| curriculum | Levels, subjects and topics in PostgreSQL | compile error: JdbcEducationLevelRepository, JdbcSubjectRepository, JdbcTopicRepository not found | 6 tests, 0 failures |
| entitlements | `restore`, `revokedAt`; entitlements in PostgreSQL | compile error: Entitlement.restore, revokedAt, JdbcEntitlementRepository not found | 5 storage + 2 domain tests, 0 failures |
| accounts | `restore` for accounts, sessions, reset codes; all three in PostgreSQL | compile error: the three `restore` factories and Jdbc… repositories not found | 13 storage + 5 domain tests, 0 failures |
| content | `ResourceState` and `restore` for the four types; one resource table | compile error: ResourceState, the four `restore` factories, JdbcResourceRepository not found | 10 storage + 4 domain tests, 0 failures |
| commerce | `Purchase.restore`; purchases in PostgreSQL | compile error: Purchase.restore, JdbcPurchaseRepository not found | 6 storage + 2 domain tests, 0 failures |
| learning | `LessonProgress.restore`; history, bookmarks, progress in PostgreSQL | compile error: LessonProgress.restore, JdbcAccessLog, JdbcBookmarkRepository, JdbcLessonProgressRepository not found | 8 storage + 2 domain tests, 0 failures |
| support | `SupportRequest.restore`; requests in PostgreSQL | compile error: SupportRequest.restore, JdbcSupportRequestRepository not found | 5 storage + 2 domain tests, 0 failures |
| notifications | `Notification.restore`; notifications and preferences in PostgreSQL | compile error: Notification.restore, JdbcNotificationRepository, JdbcPreferenceRepository not found | 7 storage + 1 domain tests, 0 failures |
| bootstrap | `Storage` and `Platform.create`: a purchased guide still opens after a restart (SRS 7.3) | compile error: Storage, Platform.create not found | 1 test; all 125 bootstrap tests, 0 failures |
| bootstrap | The running system on PostgreSQL; first-run setup only once | 2 of 2 failed: `No qualifying bean of type 'javax.sql.DataSource'` | 34 HTTP tests on PostgreSQL, 0 failures |
| rest-api | One transaction per request | the rollback test failed: `expected: <STUDENT> but was: <CONTENT_CREATOR>`; the rule listed the 3 controllers | 35 HTTP tests and 9 architecture rules, 0 failures |
| content | `describe`: what one user may see of one resource (drafts stay invisible; archived work only for buyers) | compile error: cannot find symbol `describe(Actor, ResourceRef)` | green with the module (103 content tests in the final run) |
| rest-api | Content over HTTP: authoring, publication, access, catalogue | 30 of 31 failed: 404 (see note) | 31 HTTP tests and 9 architecture rules, 0 failures |
| rest-api | Health check for the host and an uptime monitor | 1 of 1 failed: `expected: <200> but was: <404>` | 1 HTTP test, 9 architecture rules and 16 sign-in tests, 0 failures |
| rest-api | The curriculum over HTTP: anyone reads levels, subjects and topics; administrators change them | 15 of 15 failed: 12 on a 404 status, 2 on a 404 whose message ("No static resource") showed the route was missing, 1 on `expected: <true>` | 15 HTTP tests, 9 architecture and 5 dependency rules, 9 profile tests, 0 failures |
| **all** | `mvn test` from a clean copy of the project | | **496 tests, 0 failures, 0 errors** |

Notes, so the record is complete:

- **What red means here.** Red was checked when a slice's tests were first compiled: they failed because
  the classes they describe did not exist yet. Individual assertions were not run red one at a time.
- **The Lesson module** came from the first version of the project, which was written before the TDD rule
  was adopted. Its 32 tests were kept and adapted when Lesson moved into the Content module. Three new
  rules were added to it test-first: lessons need a topic, a positive duration, and are streamed.
- **Bootstrap's first green run** reported four `ClassNotFoundException` errors for classes that had been
  compiled. Re-running with no change to production code passed, as did the final full run. The cause
  looked like a stale build state.
- **REST API red runs.** The HTTP tests were run red before each endpoint existed. Two tests passed on a 404
  for the wrong reason, so they were strengthened to check the error message before being committed. The
  first-administrator test passed from the start, because `PlatformSetup` (written for registration) creates
  that account. In the content slice, the test for an unknown subject also passed on a 404 alone; it now checks
  the message too. The content controllers' first run had 19 failures for one reason: the tests' seeded
  curriculum had no topic ("A lesson must be classified under a topic"), so the test base now creates one.
- **The content API types.** To be named in HTTP requests, the value types that describe a resource
  (`ResourceDetails`, `Classification`, `DocumentFile`, the ids and so on) moved from `content.domain` to
  `content.api`. Only imports changed; the tests that use them passed unchanged.
- **The Docker image** is not covered by a unit test; it was checked by running it. In a container limited to
  512 MB and one CPU, it started in 92 s, and registration, sign-in, the profile and a request without a token
  (401) all answered correctly, using at most 162 MB.
- **JUnit 6.** Since the REST API work, every module runs on JUnit 6.0.3, the version Spring Boot 4.1 uses.
  The 337 earlier tests passed unchanged.
- **Storage red runs.** For the PostgreSQL slices, red is the compile error recorded when the test was
  committed: the classes it names did not exist yet. Those tests were not run separately before the code,
  except the last two slices, whose red runs are quoted above.
- **A live check.** After the last slice, the jar was started twice on a fresh PostgreSQL. The first start
  created the administrator and seeded the curriculum, the second found them and changed nothing, and a session
  token from before the restart was still valid.
- **Two counts.** Maven counts every row of a `@ParameterizedTest` as its own test: 511, the 496 of the last full
  run and the 15 curriculum HTTP tests, which have no parameterized rows. The catalogue below counts test
  methods (481).
- **The count today.** After the content management view and the file storage slices (12 December 2026), the
  full run in GitHub Actions counts 533 tests, 0 failures.

- **Payments over HTTP (14 December 2026).** Red, then green, in GitHub Actions: the test provider in
  `FakePaymentGatewayTest` (6), an administrator reading a user's profile in `ProfileServiceTest.Users` (3), and
  the payment endpoints in `PaymentApiTest` (14) and `PaymentModeTest` (4). The first green run failed 6 of the 14
  HTTP tests with 400: bootstrap is compiled without `-parameters`, so the test provider's path variable had no
  name. It now names it.

- **Learning over HTTP (14 December 2026).** Eight red-green pairs, each run in GitHub Actions, where every red
  commit failed and every green one passed: saving and removing resources (`LibraryApiTest`, 7), the purchased
  guides in the library (3 more in `PaymentApiTest`), the viewing history, lesson position and completion
  (`ProgressApiTest`, 12), and the dashboard and recommendations (`DashboardApiTest`, 7). Recommendations of one
  kind needed a content change first, red then green in `ContentQueryServiceTest` (2).

## The web screens (frontend)

The frontend was test-driven the same way, with `node --test` (no test library). Red is the run before the
code existed; green is the run after.

| Slice | Red (before the code) | Green |
|---|---|---|
| HTTP client, session store, account use cases, API adapter | 6 test files fail: `ERR_MODULE_NOT_FOUND` for `src/shared/http.js`, `src/shared/session.js`, `src/accounts/…` | 47 tests, 0 failures |
| Server: static files, `/api` passed to the REST API | `ERR_MODULE_NOT_FOUND` for `server.js` | 53 tests, 0 failures |
| Architecture rules | 3 of 9 fail: no module folders, no screens, no `docs/screens.md` | 62 tests, 0 failures after the screens were added |
| Account screen binders, fake DOM, guard | 2 test files fail: `ERR_MODULE_NOT_FOUND` for `src/shared/ui/screens.js` and `src/accounts/ui/…` | 87 tests, 0 failures |
| Roles shown in words | 1 fails: expected `Content creator`, got `CONTENT_CREATOR` | 88 tests, 0 failures |
| Account forms use POST | written after a live check showed the risk; failed on the forms without `method` until they got it | 89 tests, 0 failures |
| Vercel serves the screens as `server.js` does | the new test file fails: `ENOENT` for `vercel.json` | 92 tests, 0 failures |
| Profile choices: the adapter and use cases (FR-005, FR-006) | 8 of 99 fail: the four adapter methods, the exact-methods rule, the three use cases | 99 tests, 0 failures |
| Profile setup and Edit Profile list the curriculum's classes | the screen test file fails to load: no export `bindProfileSetup` | 103 tests, 0 failures, once the setup form also posts (the architecture rule caught it) |
| Curriculum module: Subject and Topic Management | the three new test files fail: `ERR_MODULE_NOT_FOUND` for `src/curriculum/…` | 122 tests, 0 failures |
| Content adapter: lessons and the curriculum's names | the new test file fails: `ERR_MODULE_NOT_FOUND` for `src/content/infrastructure/content-api.js` | 130 tests, 0 failures |
| Lesson catalogue use case (FR-010 to FR-012, FR-020) | the new test file fails: `ERR_MODULE_NOT_FOUND` for `src/content/application/catalogue.js` | 140 tests, 0 failures |
| Lessons Catalogue and Lesson Details screens | the new test file fails: `ERR_MODULE_NOT_FOUND` for `src/content/ui/content-screens.js` | 152 tests, 0 failures |
| The lesson's breadcrumb sits above its panel | written after the live check found it empty: 1 of 12 fails, expected `Refraction`, got `''` | 152 tests, 0 failures |
| Student content screens: materials, papers, guides, the by-subject pages and the details pages | each slice's tests were committed failing before its code (the `test(content)` commits of 12 December 2026) | 194 tests, 0 failures |
| Open, Watch, Download and Preview buttons (FR-013, FR-024, FR-025, FR-034, FR-035, FR-043) | 8 fail: three adapter requests, the exact-methods rule, two details-page rules, and two new test files fail to load | 209 tests, 0 failures |
| Download saves the file under the resource's title | 5 fail: two button tests, two file-name tests, and the saver's test file fails to load | 213 tests, 0 failures |
| Add Academic Material: adapter, upload to storage, use case and form (FR-027, FR-049, SRS 9.3) | 8 fail: four adapter requests, the exact-methods rule, and three new test files fail to load | 230 tests, 0 failures |
| Add Lesson, Add Question Paper and Add Premium Guide: use cases, the video's length, one binder for every Add form | 12 fail: the new and changed use-case tests, and two new test files fail to load | 243 tests, 0 failures |
| The Add Lesson form asks for a topic | 1 fails: expected `Choose a topic`, got `No topic` | 244 tests, 0 failures |
| A late answer to an earlier choice is ignored; a chosen paper that is still offered stays chosen | written after the live check linked no paper: 2 fail, a stale choice kept and a late list shown | 246 tests, 0 failures |
| Review screens: the queue, reviewing and publishing one item, requesting changes (SRS 14.1, 16.1, 16.2, FR-019, FR-038, FR-049) | 11 fail: seven adapter requests, the exact-methods rule, the catalogue's describe, and two new test files fail to load | 274 tests, 0 failures |
| The hidden attribute hides on every screen | written after the live check found the Request Changes form still showing: the new test fails, no style added | 276 tests, 0 failures |
| Published Content and Archived Content: feature, stop featuring and archive (SRS 4.3, 6.10, FR-047, FR-057) | 3 adapter tests fail (two requests and the exact-methods rule), 4 use-case tests fail, and the screens' test file fails to load | 292 tests, 0 failures |
| The four management lists; content creators see their own work (SRS 4.2, 6.10, 14.1, FR-039) | 2 adapter tests fail (the request and the exact-methods rule), 4 use-case tests fail, and the screens' test file fails to load | 301 tests, 0 failures |
| Edit Recorded Lesson and Edit Premium Guide, and Edit in the management lists (FR-039, FR-049, FR-051, SRS 14.2, 16.2) | 2 adapter tests fail, 5 use-case tests fail, 2 list tests fail, and the Add screens' test file fails to load | 316 tests, 0 failures |

Until 12 December 2026 the test command also counted the two helper files, `test/dom.js` and `test/fakes.js`,
as passing tests once each existed, so each green figure up to 152 is at most two too high. From the
student content screens row on, only real tests are counted.

A live check followed, in headless Chrome against the REST API on PostgreSQL. It covered register, My
Account, editing the name, sign out, a refused and an accepted sign-in, keeping a student off staff screens,
staff sign-in, a role change taking effect, account deletion with its confirmation, and the administrators'
deletion list. The only browser error was a missing favicon.

A second live check covered the curriculum slice, in headless Chrome against the REST API on a fresh PostgreSQL.
It passed 22 of 22 checks:
- **Administrator**: the seeded subjects are listed; adding, renaming and cancelling a rename work; a duplicate
  name is refused with its reason; topics are added to Physics and renamed.
- **Student**: profile setup lists the six classes and every subject; it asks for a class first; the saved
  choices come back ticked; Edit Profile shows and changes the class; Subject Management sends a student away.

The only browser errors were the missing favicon and the intended 409 for the duplicate subject.

A third live check covered the lesson screens, with lessons published through the API on a fresh PostgreSQL:
three published (two in S4 Physics, one free and one premium, and one in S3 Biology) and one draft. It passed
18 of 18 checks:
- **Lessons Catalogue**: it starts at the student's class (S4) and lists only that class's published lessons, never
  the draft; the cards show subject, class, duration, topic, FREE or PREMIUM, and the price; All classes, Biology
  (with its topics), Premium only, a keyword and a keyword with no match each list the right lessons, without
  reloading the page.
- **Lesson Details**: View Lesson opens the lesson's page with its details and price; an unknown lesson says it is
  not available; a visitor who is not signed in is sent to sign in.

The first run failed one check, an empty breadcrumb: the unit test had put the breadcrumb inside the lesson's panel,
unlike the page. The test was corrected first (red), then the screen. The only browser error left was the intended
404 for the unknown lesson.

## Where the tests are

Each test's name states one rule, with the SRS reference beside it, so the tests are the catalogue of rules: the
module tests in `<module>/src/test`, the journeys, storage and HTTP tests in `bootstrap/src/test`, and the web
screens' tests in `frontend/test`. [traceability.md](traceability.md) maps each requirement to its tests.
