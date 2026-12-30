# REST API

The HTTP adapter for the Flutter app and the admin dashboard (SRS 9, 15). Each controller reads the request
JSON, checks that the required fields are there, calls one use-case service and returns JSON. The business
rules stay in the modules; this module only translates between HTTP and the use cases.

Accounts, curriculum and content are done. The other modules' endpoints come next.

## Endpoints

Bodies are JSON. After signing in, send the token on every request as `Authorization: Bearer <token>`.

| Method and path | Who | Body | Success | SRS |
|---|---|---|---|---|
| `GET /api/health` | anyone | | 200 `{status: "UP"}`; never touches the database | 7.2, 7.3 |
| `POST /api/auth/register` | anyone | `{contact, password}` | 201 `{userId}` | FR-001 |
| `POST /api/auth/sign-in` | anyone | `{contact, password}` | 200 `{token, userId, role, expiresAt}`; 429 with `Retry-After` (seconds) after 10 wrong passwords for this contact within 15 minutes, even for the right one | FR-002, 7.3, A-47 |
| `GET /api/auth/session` | signed in | | 200 `{userId, role}` | FR-009 |
| `POST /api/auth/sign-out` | anyone | | 204 | FR-007 |
| `POST /api/auth/password-reset` | anyone | `{contact}` | 202, whether or not the contact has an account | FR-003, A-10 |
| `POST /api/auth/password-reset/confirm` | anyone | `{code, newPassword}` | 204; every session of the account ends | FR-003 |
| `PUT /api/auth/password` | signed in | `{currentPassword, newPassword}` | 204; every session of the account ends; 400 wrong current password | 7.3, 16.3, A-40 |
| `GET /api/me` | signed in | | 200 profile | SRS 2.2 |
| `PUT /api/me/display-name` | signed in | `{displayName}` | 204 | FR-004 |
| `PUT /api/me/education-level` | signed in | `{educationLevelId}` | 204 | FR-005 |
| `PUT /api/me/preferred-subjects` | signed in | `{subjectIds: [...]}` | 204 | FR-006 |
| `DELETE /api/me` | signed in | | 202; the account closes at once | FR-008, A-11 |
| `GET /api/admin/deletion-requests` | administrator | | 200, a list of profiles | FR-008 |
| `GET /api/admin/users` | administrator | | 200, every profile, sorted by contact | FR-009, 14.1 |
| `GET /api/admin/users/{userId}` | administrator | | 200 profile; 404 unknown | FR-009, 14.1 |
| `PUT /api/admin/users/{userId}/role` | administrator | `{role}` | 204 | FR-009 |

### Curriculum

Anyone may read the curriculum (assumption A-36). Only administrators change it, and every change is audited.
Creating something answers 201 `{id}`.

| Method and path | Who | Body | Success | SRS |
|---|---|---|---|---|
| `GET /api/curriculum/levels` | anyone | | 200 `[{id, code, name, stage}]`, by code | SRS 5.1, FR-005 |
| `POST /api/curriculum/levels` | administrator | `{code, name, stage}` | 201; 409 for a code already in use | FR-027, SRS 6.10 |
| `PUT /api/curriculum/levels/{levelId}` | administrator | `{code, name, stage}` | 204 | FR-027 |
| `GET /api/curriculum/subjects` | anyone | | 200 `[{id, name}]`, by name | SRS 5.2, FR-006 |
| `POST /api/curriculum/subjects` | administrator | `{name}` | 201; 409 for a name already in use, ignoring case | FR-027 |
| `PUT /api/curriculum/subjects/{subjectId}` | administrator | `{name}` | 204 | FR-027 |
| `GET /api/curriculum/subjects/{subjectId}/topics` | anyone | | 200 `[{id, subjectId, name}]`, by name; 404 for an unknown subject | SRS 5.3 |
| `POST /api/curriculum/subjects/{subjectId}/topics` | administrator | `{name}` | 201; 404 for an unknown subject; 409 for a name the subject already has | FR-027 |
| `PUT /api/curriculum/topics/{topicId}` | administrator | `{name}` | 204 | FR-027 |

`stage` is `LOWER_SECONDARY` or `UPPER_SECONDARY` (SRS 1.4).

### Content

Every content route needs a signed-in user (assumption A-35). A resource lives at `/api/content/{kind}/{id}`, where
`{kind}` is `lessons`, `materials`, `question-papers` or `premium-guides`. An unknown kind is 404.

| Method and path | Who | Body | Success | SRS |
|---|---|---|---|---|
| `GET /api/content` | signed in | query: `type`, `educationLevelId`, `subjectId`, `topicId`, `year`, `examinationType`, `keyword`, all optional | 200, published resources, newest first | FR-010, FR-011, FR-021, FR-031 to FR-033, FR-040, FR-053 to FR-056 |
| `GET /api/content/recent?limit=10` | signed in | | 200, the newest published resources | FR-057 |
| `GET /api/content/featured` | signed in | | 200 | FR-057 |
| `GET /api/content/{kind}/{id}` | signed in | | 200 resource, price included; 404 for unpublished work unless it is yours | FR-012, FR-036, FR-042 |
| `GET /api/content/question-papers/{id}/guides` | signed in | | 200, the published guides for the paper | FR-039 |
| `POST /api/content/{kind}/{id}/open` | signed in | | 200 delivery; 403 for premium without a purchase, or for a premium lesson without a running lesson pass | FR-013, FR-024, FR-034, FR-048, A-52 |
| `POST /api/content/{kind}/{id}/download` | signed in | | 200 delivery; 403 for lessons (streamed only) | FR-025, FR-035, SRS 13 |
| `GET /api/content/lessons/{id}/transcript` | signed in | | 200 `{storageKey, url}`; 404 when the lesson has none; 403 premium not bought | FR-017, A-37 |
| `GET /api/content/premium-guides/{id}/preview` | signed in | | 200 `{storageKey}`; 404 when there is none | FR-043 |
| `POST /api/content/lessons` | creator, administrator | `{details, accessLevel, videoKey, durationSeconds, transcriptKey?}` | 201 resource (a draft) and `Location` | FR-018, FR-017 |
| `POST /api/content/materials` | creator, administrator | `{details, accessLevel, materialType, file}` | 201 | FR-021 to FR-023, FR-027 |
| `POST /api/content/question-papers` | creator, administrator | `{details, examinationType, year?, file}` | 201 | FR-030, FR-037 |
| `POST /api/content/premium-guides` | creator, administrator | `{details, questionPaperId?, file, preview?}` | 201 | FR-039, FR-041, FR-051 |
| `PUT /api/content/{kind}/{id}/details` | its creator (draft), administrator | `details` | 204 | FR-051 |
| `GET /api/content/mine` | signed in | | 200, your own work in every status | SRS 4.2 |
| `POST /api/content/{kind}/{id}/submit` | its creator, administrator | | 204 | SRS 4.2 |
| `POST /api/content/{kind}/{id}/approve` | administrator | | 204 | FR-019 |
| `POST /api/content/{kind}/{id}/request-changes` | administrator | | 204, back to draft | FR-019 |
| `POST /api/content/{kind}/{id}/confirm-rights` | administrator | | 204 | FR-038, SRS 16.1 |
| `POST /api/content/{kind}/{id}/publish` | administrator | | 204 | SRS 6.10 |
| `POST /api/content/{kind}/{id}/archive` | administrator | | 204 | SRS 6.10, A-18 |
| `PUT /api/content/{kind}/{id}/price` | administrator | `{amount, currency}` | 204; 409 for a lesson, which a lesson pass opens; a new guide costs UGX 2,000 until changed | FR-049, A-52, A-53 |
| `PUT /api/content/{kind}/{id}/access` | administrator | `{accessLevel, price?}` (price needed for `PREMIUM`, except for a lesson, which has none) | 204 | FR-020, FR-028, FR-049, A-52 |
| `PUT /api/content/{kind}/{id}/featured` | administrator | `{featured}` | 204 | FR-057 |
| `GET /api/content/review-queue` | administrator | | 200, oldest first | SRS 14.1 |

The JSON shapes in these requests and answers:

- **`details`**: `{title, description, educationLevelId, subjectId, topicId, origin, attribution}`.
  - `origin` is one of `ORIGINAL`, `TEACHER_CREATED`, `OFFICIAL_EXAMINATION`, `THIRD_PARTY` or `LICENSED` (SRS 16.1).
  - A lesson needs a topic; other kinds may leave it out.
- **`file`** and **`preview`**: `{storageKey, format, sizeBytes}`. `format` is `PDF`, `PNG` or `JPEG`.
- **Files and videos**: already in storage, named by their key (SRS 9.3). A storage adapter will turn a key into a
  signed URL once file storage is built.
- **A resource**: `{type, id, title, description, status, educationLevelId, subjectId, topicId, accessLevel, price,
  source, publishedAt, updatedAt, featured, downloadable, durationSeconds, materialType, examinationType, year,
  questionPaperId, previewAvailable, sizeBytes, transcriptAvailable}`. `sizeBytes` is a document's file size
  (SRS 13.3). A field that does not apply to the kind is `null`.
- **A delivery**: `{type, id, storageKey, downloadAllowed}`.
- **A step the status does not allow**: 409. For example, publishing a draft, or publishing before the rights are
  confirmed.

A profile is `{userId, contact, role, status, displayName, educationLevelId, preferredSubjectIds}`. Ids are
UUID text, and a choice not made yet is `null`. Roles are `STUDENT`, `CONTENT_CREATOR` and `ADMINISTRATOR`.

### Payments

A student buys a premium resource in three steps (SRS 12.1): start the purchase at the price shown, record the
reference the provider's checkout gave, then let the server ask the provider whether the money arrived. Access is
granted only by that answer (FR-045, SRS 7.3). Until a provider is chosen, the test provider stands in for it (A-38).

| Request | Who | Body | Answer | SRS |
|---|---|---|---|---|
| `GET /api/payments/options` | anyone | | 200 `{methods, testMode, provider}`; `provider` is `none`, `test` or the real provider's name, such as `jjuma` or `flutterwave`; `methods` is empty until `PLATFORM_PAYMENTS_MODE` is set, and lists `CARD` when the provider takes cards | FR-065, A-38, A-43, A-44 |
| `POST /api/purchases` | student | `{kind, id, method}`; a lesson pass is the kind `lesson-passes` with the id `DAILY`, `WEEKLY` or `MONTHLY` | 201 purchase, `INITIATED`; a pass's `type` is `LESSON_PASS`; 400 for a way to pay that is not offered; 404 for a pass that does not exist; 409 for a free resource, a premium lesson (it opens with a pass), one already bought, or a payment for it still pending | FR-044, FR-064, A-24, A-25, A-52 |
| `GET /api/lesson-passes` | signed in | | 200 `{offers: [{plan, title, days, price}], activeUntil}`, shortest first; `activeUntil` is when your passes end, or `null` | A-52 |
| `PUT /api/admin/lesson-passes/{plan}/price` | administrator | `{amount, currency}` | 204; audited; 400 for a price of zero or less, 404 for a pass that does not exist | A-52 |
| `POST /api/purchases/{id}/payment` | its buyer | `{transactionReference}` | 200 purchase, checked with the provider: `PENDING`, `COMPLETED` or `FAILED` | FR-045, FR-050, FR-066 |
| `POST /api/purchases/{id}/check` | its buyer, administrator | | 200 purchase, a pending payment checked again | SRS 12.2, FR-072 |
| `POST /api/purchases/{id}/cancel` | its buyer | | 204, before paying | SRS 12.3 |
| `GET /api/purchases` | signed in | | 200, your purchases, newest first | FR-068 |
| `GET /api/purchases/{id}` | its buyer, administrator | | 200 purchase | FR-050, FR-067 |
| `GET /api/admin/transactions` | administrator | | 200, every purchase with its `buyer`, newest first | FR-068, SRS 14.1 |
| `GET /api/admin/transactions/{id}` | administrator | | 200 purchase with its `buyer` | FR-050 |
| `POST /api/admin/transactions/{id}/refund` | administrator | | 204; the access it paid for is removed; 409 unless completed | FR-072, A-20, A-26 |
| `POST /api/mobile-money/charges` | the buyer, when the provider takes Mobile Money | `{purchaseId, phoneNumber, network}`; `network` is `MTN` or `AIRTEL` | 201 `{purchaseId, redirect}`: the provider's page to open, or `null` when the PIN prompt goes straight to the phone; the purchase is then pending; 400 for a bad number, 409 if already being paid | SRS 12.1, A-43 |
| `POST /api/card/checkouts` | the buyer, when the provider takes cards | `{purchaseId}` of a purchase made for `CARD` | 201 `{purchaseId, redirect}`: the provider's secure card page to open; the purchase is then pending; 400 if the purchase was made for another method, 404 when the provider takes no cards, 409 if already being paid | SRS 6.8, A-44 |
| `POST /api/test-payments` | signed in, test mode only | `{amount: {amount, currency}}` | 201 `{reference}`, a pending test payment | A-38 |
| `POST /api/test-payments/{reference}` | signed in, test mode only | `{outcome}`: `SUCCEEDED`, `FAILED` or `CANCELLED` | 204; 409 once it has ended | A-38 |

A purchase is `{id, type, resourceId, title, price, method, status, transactionReference, initiatedAt, updatedAt,
completedAt, buyer}`. `status` is one of SRS 12.3's: `INITIATED`, `PENDING`, `COMPLETED`, `FAILED`, `CANCELLED` or
`REFUNDED`. `buyer` is `{id, contact, displayName}` for administrators and `null` otherwise. Outside test mode the
test provider answers 404.

### Support

Help, support requests and feedback (FR-052, FR-071, FR-072, SRS 14.1). Categories: `GUIDE_ERROR`, `PAYMENT_PROBLEM`,
`FEEDBACK`, `GENERAL`. A request is `{id, requesterId, category, message, resource, status, submittedAt, resolution,
resolvedAt}`; `resource` is the content path it is about, or `null`; `status` is `OPEN` or `RESOLVED`.

| Endpoint | Who | Body | Answer | SRS |
|---|---|---|---|---|
| `POST /api/support/requests` | signed in | `{category, message, resourceKind?, resourceId?}` | 201 `{id}` | FR-052, FR-071 |
| `GET /api/support/requests/mine` | signed in | | 200, own requests, newest first | FR-071 |
| `GET /api/support/requests/{id}` | its author, administrator | | 200 request; 403 anyone else | FR-071 |
| `GET /api/support/requests` | administrator | | 200, open requests, oldest first | FR-072, 14.1 |
| `POST /api/support/requests/{id}/resolve` | administrator | `{note}` | 204; audited | FR-072, 14.1 |

### Notifications

The signed-in user's inbox and preferences (SRS 6.9). A notification is `{id, category, title, body, about,
createdAt, read}`; `category` is `NEW_CONTENT`, `ANNOUNCEMENT`, `PURCHASE_CONFIRMATION` or `ACCOUNT_SECURITY`.

| Endpoint | Who | Body | Answer | SRS |
|---|---|---|---|---|
| `GET /api/notifications` | signed in | | 200, own notifications, newest first | 6.9 |
| `GET /api/notifications/unread-count` | signed in | | 200 `{count}` | 6.9 |
| `POST /api/notifications/{id}/read` | its recipient | | 204; 404 for anyone else | 6.9 |
| `GET /api/notifications/preferences` | signed in | | 200 `{newContentAlerts}` (off by default) | 6.9 |
| `PUT /api/notifications/preferences` | signed in | `{newContentAlerts}` | 204 | 6.9 |
| `POST /api/admin/announcements` | administrator | `{title, body}` | 204; every user gets it | 6.9 |

### Platform

The administrator's audit log and sales reports (SRS 4.3, 14.1, 16; A-41).

| Endpoint | Who | Body | Answer | SRS |
|---|---|---|---|---|
| `GET /api/admin/audit-log` | administrator | | 200 `[{actor, action, target, occurredAt}]`, newest first | 14.1, 16 |
| `GET /api/admin/settings` | administrator | | 200 `{premiumGuideReviewRequired, questionPapersFree}` | 14.1, A-42 |
| `PUT /api/admin/settings` | administrator | `{premiumGuideReviewRequired}` | 204; audited | 14.1, A-42 |
| `GET /api/admin/sales-report?from=2026-11-15&to=2026-12-14` | administrator | | 200 `{from, to, lines: [{resource, title, purchases, revenue}], totals}`, best-selling first; a pass's `resource` is `lesson-passes/WEEKLY`; 400 for a bad period | 4.3, 14.1 |

### Learning

What a student saved, bought, opened and completed (SRS 6.7), and what the home screen recommends (SRS 8.1).
Opening a resource with `POST /api/content/{kind}/{id}/open` is what records it in the history (FR-059).

| Request | Who | Body | Answer | SRS |
|---|---|---|---|---|
| `GET /api/learning/saved` | student | | 200, saved resources, the most recently saved first; withdrawn ones left out | FR-063, A-29 |
| `PUT /api/learning/saved/{kind}/{id}` | student | | 204; saving again changes nothing; 404 unless published | FR-016, FR-026, FR-063 |
| `DELETE /api/learning/saved/{kind}/{id}` | student | | 204, whether or not it was saved | FR-063 |
| `GET /api/learning/purchased` | student | | 200, resources bought and not refunded, archived ones included | FR-046, FR-047, A-18, A-20 |
| `GET /api/learning/history` | student | | 200, every resource opened, once each, the latest first | FR-059, FR-060 |
| `GET /api/learning/lessons/{id}/progress` | student | | 200 `{lessonId, positionSeconds, completed, completedAt}`; 0 until a position is saved | FR-014, FR-061 |
| `PUT /api/learning/lessons/{id}/position` | student | `{positionSeconds}` | 204; 409 for a lesson not opened yet; 400 past its end | FR-014, A-28 |
| `POST /api/learning/lessons/{id}/complete` | student | | 204; the first completion time is kept; 409 for a lesson not opened yet | FR-061, A-28, A-31 |
| `GET /api/learning/dashboard` | student | | 200 `{recent, saved, purchased}`; `recent` holds the five latest history lines | FR-062, A-30 |
| `GET /api/learning/recommended?type=&limit=10` | signed in | | 200, published resources at your class in your preferred subjects, newest first; none until a class is chosen | FR-058, SRS 8.1 |

Saved, purchased and recommended resources have the catalogue's shape. A history line is `{resource,
lastAccessedAt, resumeAtSeconds, completed}`: `resumeAtSeconds` is `null` until a lesson's position is saved.

## Errors

Every error is an RFC 9457 problem detail, `{type, title, status, detail, instance}`, sent as
`application/problem+json`. The `detail` says what was wrong.

| Status | When | What the app should do |
|---|---|---|
| 400 | a field is missing or invalid; `detail` names the field | show the message |
| 401 | no valid session, or wrong credentials (comes with `WWW-Authenticate: Bearer`) | go to sign-in |
| 403 | signed in, but the role is not allowed | show "not allowed" |
| 404 | no such thing, or it is hidden from this user | show "not found" |
| 409 | it clashes with existing data, or the current state does not allow it | show the message |
| 500 | an unexpected failure; nothing the request changed was kept, so it is safe to try again | show "try again" |

Each request is one database transaction: if it fails part-way, none of its changes are kept.

## Main parts

- `RestApiConfiguration`: finds the controllers; bootstrap imports it
- `http/ApiExceptionHandler`: the error table above, in one place
- `http/SignedInActorResolver`: a controller parameter of type `Actor` means "signed-in users only"
- `http/Fields`: field checks whose 400 names the field
- `accounts/`: `AuthController`, `ProfileController`, `UserAdminController` and the `ProfileJson` shape.
- `content/`: one controller per use-case service:
  - `AuthoringController`: upload and edit;
  - `PublicationController`: review, publish and price;
  - `ContentAccessController`: open, download and preview;
  - `CatalogueController`: browse and search.

  `ContentJson` holds their JSON shapes, and `ResourcePaths` maps `/{kind}/{id}` to resources.
- `commerce/`: `PurchaseController` (the student's purchases and the payment options), `TransactionController` (the
  administrator's transactions and refunds), `PurchaseJson`, and `PaymentOptions` (which ways to pay are on).
  The test provider is `bootstrap/TestPaymentProvider`, because it drives the fake gateway adapter.
- `learning/`: `LibraryController` (saved and purchased), `ProgressController` (history, lesson position and
  completion), `DashboardController` (the dashboard and recommendations) and their `LearningJson` shapes.

Every controller is `@Transactional` (`ArchitectureTest.everyControllerRunsEachRequestInOneTransaction`).

## Facts

- **Depends on:** shared-kernel, curriculum, accounts, content, commerce, learning, Spring Web MVC, Spring transactions
- **Rule:** uses only other modules' `api` and `application` packages, never `domain`, ports or adapters
  (`ArchitectureTest.theRestApiCallsUseCasesOnly`)
- **SRS:** 6.1 to 6.8, 6.10, 7.3, 8.1, 9, 12, 13, 14.1, 14.2, 15, 16.1
- **Tests:** the HTTP tests live in `bootstrap/src/test/java/com/learningplatform/bootstrap/http`, because
  they start the whole system. Run them with `mvn -pl bootstrap -am test`.
