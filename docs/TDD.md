# Test-Driven Development

Every module was built test-first. This file records how it was done, the red and green evidence per
module, and a catalogue of every test grouped by module. The catalogue is the readable list of rules
the code follows.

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

## Test catalogue

Generated from the test sources. Each line is one test method; brackets hold the SRS section,
requirement (FR-…) or assumption (A-…) it checks, where one is noted.
<!-- generated from the test sources: 481 test methods -->

### shared-kernel (8 tests)


**[ActorTest](../shared-kernel/src/test/java/com/learningplatform/sharedkernel/ActorTest.java)** (3)

- An actor holding one of the allowed roles may proceed
- An actor without an allowed role is denied
- An actor must have an identity and a role

**[MoneyTest](../shared-kernel/src/test/java/com/learningplatform/sharedkernel/MoneyTest.java)** (5)

- Ugandan shillings cannot have a fractional part
- Equal amounts are equal whatever their written scale
- Adds amounts of the same currency
- Refuses to add different currencies
- Only amounts above zero are positive

### curriculum (24 tests)


**[CurriculumServiceTest](../curriculum/src/test/java/com/learningplatform/curriculum/application/CurriculumServiceTest.java)** (14)

- *Permissions*
  - Only administrators may change the curriculum
  - Curriculum changes are audited
- *Subjects*
  - An administrator can add a subject beyond the initial four
  - Subject names are unique ignoring case
  - A subject cannot be renamed to another subjects name
  - Renaming a subject to its own name is allowed
- *Topics*
  - A topic is created under an existing subject
  - A topic belongs only to its own subject
  - A topic cannot be created for an unknown subject
  - Topic names are unique within a subject only
- *Education levels*
  - Lower and upper secondary levels can both be added
  - An education level can be edited
  - Education level codes are unique
  - Unknown levels do not exist

**[EducationLevelTest](../curriculum/src/test/java/com/learningplatform/curriculum/domain/EducationLevelTest.java)** (3)

- A level needs a code a name and a stage
- Editing changes code name and stage
- A rejected edit changes nothing

**[SubjectTest](../curriculum/src/test/java/com/learningplatform/curriculum/domain/SubjectTest.java)** (4)

- A subject must have a name
- Surrounding spaces are not part of the name
- Renaming replaces the name
- A rejected rename keeps the old name

**[TopicTest](../curriculum/src/test/java/com/learningplatform/curriculum/domain/TopicTest.java)** (3)

- A topic must belong to a subject
- A topic must have a name
- Renaming keeps the topic under its subject

### entitlements (12 tests)


**[EntitlementServiceTest](../entitlements/src/test/java/com/learningplatform/entitlements/application/EntitlementServiceTest.java)** (7)

- There is no access without an entitlement
- A grant gives that user access to that resource only
- Granting twice for the same purchase creates only one entitlement
- Lists the resources a user is entitled to
- Revoking the purchase removes the access it gave
- Revoking a purchase that granted nothing is reported
- Holders of a resource are the users with active access

**[EntitlementTest](../entitlements/src/test/java/com/learningplatform/entitlements/domain/EntitlementTest.java)** (5)

- A new entitlement is active
- A revoked entitlement is no longer active
- An entitlement needs a user a resource and the grant that created it
- A revoked entitlement tells when it was revoked
- A stored entitlement can be restored with its revocation

### accounts (55 tests)


**[AuthenticationServiceTest](../accounts/src/test/java/com/learningplatform/accounts/application/AuthenticationServiceTest.java)** (19)

- *Registration*
  - A student can register with an email address and sign in
  - A student can register with a phone number and sign in
  - Self registered accounts are students
  - A contact can only be registered once
  - The password is never stored as typed
  - Registration is announced to other modules
  - Only one first administrator can be created
- *Sign in and sessions*
  - Wrong password and unknown contact are denied alike
  - A session token identifies the actor and role
  - Sessions expire
  - Signing out ends the session
  - An unknown token is denied
- *Password reset*
  - A reset code is sent to the registered contact
  - An unknown contact receives nothing
  - The code replaces the password
  - A code works only once
  - An expired code is refused
  - Resetting the password ends old sessions and is announced
  - The new password must follow the password policy

**[ProfileServiceTest](../accounts/src/test/java/com/learningplatform/accounts/application/ProfileServiceTest.java)** (10)

- *Profile*
  - A user can change their display name
  - A student selects an existing education level
  - An unknown education level is rejected
  - A student selects preferred subjects
  - One unknown subject rejects the whole selection
- *Account deletion*
  - Requesting deletion ends sessions and blocks sign in
  - Administrators see pending deletion requests
- *Roles*
  - An administrator can make a user a content creator
  - Only administrators can assign roles
  - Role changes are audited

**[ContactIdentifierTest](../accounts/src/test/java/com/learningplatform/accounts/domain/ContactIdentifierTest.java)** (4)

- An email address is recognised and stored in lower case
- A phone number is recognised with spaces removed
- Malformed email addresses are rejected
- Phone numbers without an international prefix or digits are rejected

**[PasswordPolicyTest](../accounts/src/test/java/com/learningplatform/accounts/domain/PasswordPolicyTest.java)** (3)

- Passwords shorter than eight characters are rejected
- An eight character password is accepted
- A missing password is rejected

**[SessionAndResetTokenTest](../accounts/src/test/java/com/learningplatform/accounts/domain/SessionAndResetTokenTest.java)** (7)

- *Sessions*
  - A session is active until it expires
  - A revoked session is no longer active
  - A session must expire after it is issued
  - A stored session is restored with its revocation
- *Password reset tokens*
  - A reset code can be used only once
  - An expired reset code cannot be used
  - A stored reset code is restored with its use

**[UserAccountTest](../accounts/src/test/java/com/learningplatform/accounts/domain/UserAccountTest.java)** (9)

- A new account is active and can sign in
- Requesting deletion stops the account from signing in
- Deletion can only be requested once
- An account pending deletion cannot be changed
- A display name must not be blank
- Preferred subjects are copied
- A stored account is restored with its profile
- A restored account awaiting deletion still cannot sign in
- A deletion time is restored exactly when deletion was requested

**[Pbkdf2PasswordHasherTest](../accounts/src/test/java/com/learningplatform/accounts/infrastructure/Pbkdf2PasswordHasherTest.java)** (3)

- The right password matches its hash
- The same password hashes differently each time because of the salt
- A malformed stored hash never matches

### content (86 tests)


**[ContentAccessServiceTest](../content/src/test/java/com/learningplatform/content/application/ContentAccessServiceTest.java)** (17)

- A student opens a published free resource
- Unpublished resources are invisible to students
- Premium content needs an entitlement
- An entitled student opens premium content
- Purchased content stays available after archiving
- Archived free content is no longer offered
- Administrators preview unpublished content
- Creators open their own drafts but not others
- Lessons cannot be downloaded
- Free question papers can be downloaded
- Opening by a student is announced
- A guide preview needs no purchase
- Anyone signed in sees the price of a published premium resource before buying it
- Unpublished work is described only to its creator and administrators
- An archived resource is described only to those who bought it
- Looking at the details is not recorded as opening
- An unknown resource is not found

**[ContentAuthoringServiceTest](../content/src/test/java/com/learningplatform/content/application/ContentAuthoringServiceTest.java)** (7)

- Students cannot upload content
- An upload starts as the creators draft
- The classification must use an existing level and subject
- The topic must belong to the chosen subject
- Creators edit only their own drafts
- Administrators can correct a published resource
- A guide can only be linked to an existing question paper

**[ContentQueryServiceTest](../content/src/test/java/com/learningplatform/content/application/ContentQueryServiceTest.java)** (14)

- *Lessons*
  - Lessons are browsed by subject and level
  - Lessons are filtered by topic
  - A lesson summary shows what the app displays
  - Only published resources appear
- *Question papers and guides*
  - Papers are filtered by subject level and year
  - A paper summary shows year and source
  - A paper links to its guides
  - Guides show their price before purchase
- *Search and discovery*
  - Keyword search covers every resource type
  - Search results can be filtered by subject and level
  - Recently added resources come newest first
  - Featured resources are listed
  - Recommendations match the students level and subjects
  - Free and premium are distinguished

**[PublicationServiceTest](../content/src/test/java/com/learningplatform/content/application/PublicationServiceTest.java)** (10)

- A creator submits their own draft for review
- A creator cannot submit someone elses draft
- Only administrators approve and publish
- Publishing makes the resource visible and is announced
- Review and publication steps are audited
- Requested changes send the resource back to its creator
- Archiving hides the resource and is announced
- Only administrators set prices
- The review queue lists submitted resources
- Unknown resources are reported

**[PublicationRulesTest](../content/src/test/java/com/learningplatform/content/domain/PublicationRulesTest.java)** (8)

- Publishing requires confirmed distribution rights
- A premium resource cannot be published without a price
- Publishing records the publication date
- Editing records the update date
- A price must be above zero
- Only premium resources have a price
- Making a resource free removes its price
- Archived resources cannot be edited

**[RestoringResourcesTest](../content/src/test/java/com/learningplatform/content/domain/RestoringResourcesTest.java)** (4)

- A published premium lesson comes back published
- The other resource types come back too
- The rules still apply to a restored resource
- Impossible stored states are refused

**[PremiumGuideTest](../content/src/test/java/com/learningplatform/content/domain/guide/PremiumGuideTest.java)** (5)

- Premium guides are always paid
- A guide can be published once it has a price
- A guide may belong to a question paper
- The preview is optional
- Guides can be downloaded once access is granted

**[LessonTest](../content/src/test/java/com/learningplatform/content/domain/lesson/LessonTest.java)** (18)

- *Creation*
  - New lesson is a draft with the given id and title
  - Rejects null id
  - Rejects null title
  - Rejects blank title
  - A lesson must be classified under a topic
  - A lesson must have a positive duration
  - Lessons are streamed not downloaded
- *Valid transitions*
  - Submit for review moves draft to submitted for review
  - Approve moves submitted for review to approved
  - Request changes returns submitted for review to draft
  - Publish moves approved to published
  - Archive moves published to archived
  - Lesson returned for changes can be resubmitted and published
- *Invalid transitions*
  - Submit for review is only allowed from draft
  - Approve is only allowed from submitted for review
  - Request changes is only allowed from submitted for review
  - Publish is only allowed from approved
  - Archive is only allowed from published

**[QuestionPaperTest](../content/src/test/java/com/learningplatform/content/domain/paper/QuestionPaperTest.java)** (3)

- Question papers are always free
- Question papers can be downloaded
- The year is optional

### commerce (51 tests)


**[PurchaseServiceTest](../commerce/src/test/java/com/learningplatform/commerce/application/PurchaseServiceTest.java)** (27)

- *Starting a purchase*
  - A student starts a purchase at the displayed price (FR-044, FR-064)
  - Starting a purchase never grants access by itself (SRS 7.2)
  - Only students buy resources (SRS 4.1)
  - Unknown or unpublished resources cannot be bought
  - Free resources are not sold (SRS 6.4: free papers stay free)
  - A resource the student already owns is not sold again (prevents duplicate charges)
  - A later price change does not change a started purchase (FR-049)
- *Paying*
  - A verified payment completes the purchase and grants access (SRS 12.1, FR-045, FR-046, FR-066)
  - A completed purchase is confirmed (FR-067: Notifications sends the confirmation)
  - A pending payment grants nothing until the provider confirms it (FR-069, SRS 7.2)
  - A declined payment is recorded as failed and grants nothing (SRS 12.2 steps 11-12)
  - A payment the provider cancelled is recorded as cancelled (FR-069)
  - A transaction the provider does not know is treated as failed (SRS 7.3, 17.2: confirmations cannot be forged)
  - A payment for the wrong amount is not accepted (A-22)
  - One transaction cannot pay for two purchases (FR-070)
  - Checking a completed purchase again grants and confirms nothing twice (FR-070)
  - Only the buyer submits the payment
  - An unknown purchase is not found
- *Retrying* (SRS 12.2 steps 13-14)
  - A student can retry after a failed payment
  - Retrying cancels an earlier attempt that was never paid
  - Retrying while a payment is still pending is refused after asking the provider
  - Retrying after a pending payment went through grants access instead of charging again
  - A student can cancel a purchase they have not paid for
  - Nobody else can cancel a students purchase
- *History* (FR-050, FR-068)
  - Students see their own purchases newest first
  - A purchase is visible to its buyer and to administrators only
  - An administrator can recheck a students payment with the provider (FR-071, FR-072: corrections)

**[TransactionAdminServiceTest](../commerce/src/test/java/com/learningplatform/commerce/application/TransactionAdminServiceTest.java)** (8)

- Administrators see every transaction newest first (FR-068)
- Only administrators see all transactions
- A refund removes access and is audited (FR-072, A-20)
- Only completed purchases can be refunded
- Only administrators refund
- The sales report counts completed purchases in the period (SRS 4.3, 14.1)
- Only administrators see sales reports
- A report period must not end before it starts

**[PaymentStatusTest](../commerce/src/test/java/com/learningplatform/commerce/domain/PaymentStatusTest.java)** (3)

- These transitions are allowed
- Every other transition is refused
- Only initiated and pending purchases are still open

**[PurchaseTest](../commerce/src/test/java/com/learningplatform/commerce/domain/PurchaseTest.java)** (13)

- A new purchase is initiated and records what was bought and when (FR-050, SRS 10.3)
- The price must be positive
- Recording the transaction reference makes the payment pending (FR-050)
- The transaction reference must not be blank
- A transaction reference is recorded only once
- Completing records the completion time
- A purchase cannot complete without a payment being recorded (SRS 7.2)
- A student can cancel before paying
- Failed purchases are final (FR-069: a retry is a new purchase)
- Only a completed purchase can be refunded (FR-072)
- The error names both statuses (easier debugging)
- A stored purchase is restored with its payment state
- Impossible stored payment states are refused

### learning (37 tests)


**[DashboardServiceTest](../learning/src/test/java/com/learningplatform/learning/application/DashboardServiceTest.java)** (4)

- The dashboard shows recent saved and purchased resources
- The dashboard shows at most five recent resources (A-30)
- A new student has an empty dashboard
- The dashboard is for students

**[LibraryServiceTest](../learning/src/test/java/com/learningplatform/learning/application/LibraryServiceTest.java)** (9)

- A student saves lessons and materials for later
- Saving twice keeps one entry
- A saved resource can be removed
- Only published resources can be saved
- A saved resource that is withdrawn leaves the list (A-29)
- Saved lists are personal
- Saving is for students
- Purchased guides appear in the library (FR-046)
- Purchased resources stay in the library after they are withdrawn (FR-047, A-18)

**[ProgressServiceTest](../learning/src/test/java/com/learningplatform/learning/application/ProgressServiceTest.java)** (13)

- *History* (FR-059, FR-060)
  - Opening a resource records it
  - Recent resources are newest first and listed once
  - The list is limited
  - Students see only their own history
  - History belongs to students (FR-059 "a registered student")
- *Resuming lessons* (FR-014)
  - The last viewing position is remembered
  - A position must lie within the lesson
  - Progress is kept only for lessons
  - A lesson must be opened before progress is saved (A-28: opening is where access is checked)
  - A lesson without progress has none
- *Completion* (FR-061)
  - A student marks a lesson completed
  - Opening a lesson does not complete it
  - Another students completion is not mine

**[UsageReportServiceTest](../learning/src/test/java/com/learningplatform/learning/application/UsageReportServiceTest.java)** (3)

- The report counts opens and distinct students per resource in the period
- Only administrators see usage reports
- A report period must not end before it starts

**[LessonProgressTest](../learning/src/test/java/com/learningplatform/learning/domain/LessonProgressTest.java)** (8)

- Progress starts at the beginning and not completed
- Only lessons have progress (FR-014, FR-061 are about lessons)
- The last viewing position is remembered (FR-014)
- A position cannot be negative
- Completion is recorded once at the first time (FR-061)
- Rewatching a completed lesson keeps it completed
- Stored progress is restored and still keeps the first completion
- Stored progress must still be valid

### support (16 tests)


**[SupportServiceTest](../support/src/test/java/com/learningplatform/support/application/SupportServiceTest.java)** (8)

- A student reports an error in a guide (FR-052)
- A student reports a payment problem (FR-071)
- A reported resource must exist
- Students see their own requests newest first
- A request is visible to its author and to administrators only
- Administrators work through open requests oldest first (SRS 4.3)
- Resolving a request is audited (SRS 7.3)
- Only administrators manage requests

**[SupportRequestTest](../support/src/test/java/com/learningplatform/support/domain/SupportRequestTest.java)** (8)

- A new request is open
- A request must say something
- A guide error must name the premium guide (FR-052)
- Resolving records who resolved it how and when
- A resolution must explain what was done
- A resolved request cannot be resolved again
- A stored request is restored with its resolution
- A stored request must still be valid

### notifications (16 tests)


**[NotificationEventHandlersTest](../notifications/src/test/java/com/learningplatform/notifications/application/NotificationEventHandlersTest.java)** (5)

- A completed purchase is confirmed to the buyer (FR-067)
- A password change is a security alert (SRS 6.9 "account-security events")
- New content is announced only to users who asked for it (SRS 6.9, A-33: promotional alerts are opt-in)
- Withdrawing a resource tells those who bought it (SRS 6.9 "changes to purchased-resource availability")
- Notifications are pushed to the device (SRS 9.3 push notification service)

**[NotificationServiceTest](../notifications/src/test/java/com/learningplatform/notifications/application/NotificationServiceTest.java)** (6)

- An announcement reaches every registered user (SRS 6.9 "platform announcements")
- Only administrators announce (SRS 4.3 "Manage notifications")
- The inbox is newest first and personal
- A user marks a notification read
- Nobody else can mark my notification read
- New content alerts are off until the user turns them on (A-33)

**[NotificationTest](../notifications/src/test/java/com/learningplatform/notifications/domain/NotificationTest.java)** (5)

- A new notification is unread
- Reading is recorded once at the first time
- A notification needs a title and a body
- Only new content alerts are promotional (SRS 6.9, A-33)
- A stored notification is restored with its read time

### bootstrap (176 tests)


**[AccountJourneyTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/AccountJourneyTest.java)** (3)

- A forgotten password is reset and the student is alerted (FR-003)
- The curriculum is seeded with ugandan secondary levels and core subjects (A-01, A-05)
- A student chooses their level and subjects (FR-004, FR-005)

**[ArchitectureTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/ArchitectureTest.java)** (9)

- The sources were found
- Modules use each other only through their API packages
- The REST API calls use cases only
- Every controller runs each request in one transaction
- The shared kernel depends on no other module
- The domain does not depend on application or infrastructure
- The application layer does not depend on infrastructure
- The API exposes no internals
- Domain and application code use no frameworks

**[AuthenticationApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/AuthenticationApiTest.java)** (16)

- *Registration*
  - Anyone can register with a contact and a password (FR-001)
  - A contact can have only one account
  - A short password is rejected (A-07)
  - A missing field is rejected by name
  - Malformed JSON is a bad request
  - Every error is a problem detail (RFC 9457: one error format the apps can rely on)
- *Sign in and sessions*
  - Signing in gives a session token (FR-002)
  - The token identifies the user on later requests
  - A wrong password and an unknown contact get the same answer (FR-002: accounts cannot be discovered)
  - A request without a token must sign in first
  - An unknown token is rejected
  - Signing out ends the session (FR-007)
- *Password reset*
  - Asking for a reset looks the same whether or not the contact exists (A-10)
  - The code sent to the user sets a new password (FR-003)
  - A new password ends every existing session (FR-003)
  - A wrong code is rejected

**[ContentAccessApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/ContentAccessApiTest.java)** (4)

- A student opens a free lesson by its video (FR-013, SRS 9.3)
- Free question papers download but lessons do not (FR-035, SRS 13.1, 13.2)
- A guides free preview needs no purchase (FR-043, SRS 11.1)
- A guide without a preview has none

**[ContentAuthoringApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/ContentAuthoringApiTest.java)** (8)

- A creator uploads a lesson as a draft (FR-018, SRS 14.2)
- Materials papers and guides are uploaded too (FR-027, FR-037, FR-051, FR-039)
- Students cannot upload (FR-018, SRS 4.2: creators and administrators upload)
- A missing field is a bad request that names it
- An unknown choice is a bad request that lists the choices
- A subject outside the curriculum is not found (SRS 14.2 step 29)
- A creator edits their draft but not someone elses (FR-051, SRS 4.2-4.3)
- A creator lists their own work in every status

**[ContentCatalogueApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/ContentCatalogueApiTest.java)** (6)

- Papers are filtered by level subject year and type (FR-031 to FR-033, SRS 8.3)
- The guides for a paper are listed with the paper (FR-039)
- Featured and recently added work is listed (FR-057)
- A limit below one is a bad request
- Content is for signed in users (assumption A-35)
- An unknown kind of resource is not found and a malformed id is a bad request

**[ContentPublicationApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/ContentPublicationApiTest.java)** (13)

- A lesson goes from draft to published and students find it (SRS 6.10, 14.2, FR-019, FR-038)
- Unpublished work is invisible to students
- Requesting changes sends the work back to its creator (FR-019)
- Only administrators approve and publish (FR-019)
- A step that the status does not allow is a conflict
- Publishing needs confirmed distribution rights (SRS 16.1)
- Archived free work is no longer offered
- A premium lesson shows its price but opens only after a purchase (FR-042, FR-048, FR-049, FR-064)
- Only administrators set prices (FR-049)
- A resource is made free or premium (FR-020, FR-028, FR-049)
- Making a resource premium needs a price
- An unknown currency is a bad request
- Every publication step is audited (SRS 7.3, 17.2)

**[CurriculumApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/CurriculumApiTest.java)** (15)

- *Reading* (A-36)
  - Anyone sees the six secondary levels in order (SRS 5.1, A-01, A-05)
  - Anyone sees the four science subjects (SRS 5.2, A-01)
  - The topics of a subject are listed by name (SRS 5.3)
  - The topics of an unknown subject are not found
- *Changing* (FR-027, SRS 6.10)
  - An administrator adds an education level (SRS 5.1 "configurable")
  - An administrator edits an education level
  - A level code can be used only once (A-02)
  - An unknown stage is rejected by name
  - An administrator adds and renames a subject (SRS 21.6)
  - Subject names are unique ignoring case (A-03)
  - An administrator adds and renames a topic (SRS 5.3)
  - A topic needs an existing subject
  - A missing name is rejected by name
  - Only administrators change the curriculum (FR-009)
  - Curriculum changes are audited (SRS 7.3, 17.2)

**[DatabaseApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/DatabaseApiTest.java)** (3)

- A user registered through the API is stored in PostgreSQL (FR-001)
- Starting again on the same database sets nothing up twice
- A request that fails part way keeps none of its changes

**[DatabaseMigrationsTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/DatabaseMigrationsTest.java)** (3)

- Every module has its own schema
- Every schema keeps its own migration history (modules can change their tables independently)
- Migrating again changes nothing (every start of the application runs the migrations)

**[DependencyStabilityTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/DependencyStabilityTest.java)** (5)

- Every module was read
- Dependencies point towards more stable modules (SDP)
- There are no dependency cycles (ADP (Maven also refuses cycles; this test explains it))
- The shared kernel is maximally stable and bootstrap maximally unstable
- Only bootstrap depends on every module (the composition root is the only place that sees everything)

**[HealthApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/HealthApiTest.java)** (1)

- Anyone can see that the API is running

**[InMemoryEventBusTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/InMemoryEventBusTest.java)** (4)

- An event reaches every handler of its type in subscription order
- Handlers of other event types are not called
- Handlers receive the event itself
- Every published event is kept for debugging

**[LessonJourneyTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/LessonJourneyTest.java)** (1)

- A teacher uploads a lesson that students learn from

**[PlatformRestartTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PlatformRestartTest.java)** (1)

- A purchased guide still opens after a restart

**[PostgresAccountsStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresAccountsStorageTest.java)** (13)

- *User accounts*
  - A new account comes back with every field
  - A full profile is kept
  - Clearing the preferred subjects is kept
  - A deletion request is kept
  - An account is found by its email or phone number
  - A contact belongs to one account only
  - An unknown id finds nothing
- *Sessions*
  - A session comes back with every field
  - Signing out is kept
  - Sessions are found by user
  - An unknown token finds nothing
- *Password reset tokens*
  - A reset code comes back and its use is kept
  - An unknown code finds nothing

**[PostgresAuditTrailTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresAuditTrailTest.java)** (3)

- An entry keeps every field
- Entries come back oldest first
- Entries outlive the object that wrote them (SRS 7.3: the log must survive a restart)

**[PostgresCommerceStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresCommerceStorageTest.java)** (6)

- A new purchase comes back with every field
- The payment state is kept
- Purchases are found by buyer
- A purchase is found by its transaction reference
- A transaction reference pays for one purchase only
- An unknown id finds nothing

**[PostgresContentStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresContentStorageTest.java)** (10)

- A lesson comes back with every field
- A lesson without a transcript comes back
- An academic material comes back with every field
- Question papers come back with or without a year
- Guides come back with or without a paper and a preview
- The workflow state is kept
- An archived resource stays archived
- Edited details are kept
- A resource is found by its type and id
- All resources are listed

**[PostgresCurriculumStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresCurriculumStorageTest.java)** (6)

- *Education levels*
  - A saved level comes back with every field
  - Saving again keeps the edit
  - An unknown id finds nothing
- *Subjects*
  - Saved subjects come back
  - A rename is kept
- *Topics*
  - Topics are found by their subject

**[PostgresEntitlementStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresEntitlementStorageTest.java)** (5)

- A saved entitlement comes back with every field
- A revocation is kept
- Entitlements are found by user
- Entitlements are found by resource
- An unknown source finds nothing

**[PostgresLearningStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresLearningStorageTest.java)** (8)

- *Access records*
  - A students records come back in the order they were added
  - Records are found in a time window
- *Bookmarks*
  - A bookmark comes back and is found by student
  - Saving the same resource again keeps one bookmark
  - A deleted bookmark is gone
- *Lesson progress records*
  - New progress comes back with every field
  - The position and the completion are kept
  - Progress belongs to one student and one lesson

**[PostgresNotificationsStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresNotificationsStorageTest.java)** (7)

- *Notifications*
  - A notification comes back with every field
  - A notification not about a resource comes back
  - Reading is kept
  - Notifications are found by recipient
  - An unknown id finds nothing
- *Preferences*
  - Preferences come back and a choice is kept
  - Every users preferences are listed

**[PostgresSupportStorageTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/storage/PostgresSupportStorageTest.java)** (5)

- A request comes back with every field
- A request without a resource comes back
- The resolution is kept
- Requests are found by requester
- An unknown id finds nothing

**[PremiumGuideJourneyTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/PremiumGuideJourneyTest.java)** (5)

- The free paper never depends on buying the guide (SRS 6.4)
- A student buys the guide for a paper (SRS 12.1)
- A failed payment grants nothing and the student can retry (SRS 12.2)
- A stuck payment is reported and corrected by an administrator (FR-069, FR-071, FR-072)
- Withdrawing a guide keeps it for buyers and tells them (SRS 6.9, FR-047, A-18)

**[ProfileApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/ProfileApiTest.java)** (9)

- A new account shows its contact and role and no choices yet
- The student changes their display name (FR-004)
- A blank display name is rejected
- The student selects their class (FR-005)
- Only levels the curriculum offers can be selected (FR-005)
- An id that is not an id is a bad request
- The student chooses preferred subjects (FR-006)
- Asking to delete the account closes it at once (FR-008, A-11)
- My account needs a session

**[UserAdminApiTest](../bootstrap/src/test/java/com/learningplatform/bootstrap/http/UserAdminApiTest.java)** (7)

- The first administrator comes from the setup configuration (A-12)
- An administrator makes a student a content creator (FR-009)
- A signed in student may not manage users (FR-009: signed in but not allowed is 403, not 401)
- Administrators see who asked for their account to be deleted (FR-008, A-11)
- A student cannot see deletion requests
- An unknown role is a bad request that lists the roles
- An unknown user is not found
