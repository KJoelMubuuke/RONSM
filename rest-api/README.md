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
| `POST /api/auth/sign-in` | anyone | `{contact, password}` | 200 `{token, userId, role, expiresAt}` | FR-002 |
| `GET /api/auth/session` | signed in | | 200 `{userId, role}` | FR-009 |
| `POST /api/auth/sign-out` | anyone | | 204 | FR-007 |
| `POST /api/auth/password-reset` | anyone | `{contact}` | 202, whether or not the contact has an account | FR-003, A-10 |
| `POST /api/auth/password-reset/confirm` | anyone | `{code, newPassword}` | 204; every session of the account ends | FR-003 |
| `GET /api/me` | signed in | | 200 profile | SRS 2.2 |
| `PUT /api/me/display-name` | signed in | `{displayName}` | 204 | FR-004 |
| `PUT /api/me/education-level` | signed in | `{educationLevelId}` | 204 | FR-005 |
| `PUT /api/me/preferred-subjects` | signed in | `{subjectIds: [...]}` | 204 | FR-006 |
| `DELETE /api/me` | signed in | | 202; the account closes at once | FR-008, A-11 |
| `GET /api/admin/deletion-requests` | administrator | | 200, a list of profiles | FR-008 |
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
| `POST /api/content/{kind}/{id}/open` | signed in | | 200 delivery; 403 for premium without a purchase | FR-013, FR-024, FR-034, FR-048 |
| `POST /api/content/{kind}/{id}/download` | signed in | | 200 delivery; 403 for lessons (streamed only) | FR-025, FR-035, SRS 13 |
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
| `PUT /api/content/{kind}/{id}/price` | administrator | `{amount, currency}` | 204 | FR-049 |
| `PUT /api/content/{kind}/{id}/access` | administrator | `{accessLevel, price?}` (price needed for `PREMIUM`) | 204 | FR-020, FR-028, FR-049 |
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
  questionPaperId, previewAvailable}`. A field that does not apply to the kind is `null`.
- **A delivery**: `{type, id, storageKey, downloadAllowed}`.
- **A step the status does not allow**: 409. For example, publishing a draft, or publishing before the rights are
  confirmed.

A profile is `{userId, contact, role, status, displayName, educationLevelId, preferredSubjectIds}`. Ids are
UUID text, and a choice not made yet is `null`. Roles are `STUDENT`, `CONTENT_CREATOR` and `ADMINISTRATOR`.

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

Every controller is `@Transactional` (`ArchitectureTest.everyControllerRunsEachRequestInOneTransaction`).

## Facts

- **Depends on:** shared-kernel, curriculum, accounts, content, Spring Web MVC, Spring transactions
- **Rule:** uses only other modules' `api` and `application` packages, never `domain`, ports or adapters
  (`ArchitectureTest.theRestApiCallsUseCasesOnly`)
- **SRS:** 6.1 to 6.6, 6.10, 7.3, 9, 13, 14.1, 14.2, 15, 16.1
- **Tests:** the HTTP tests live in `bootstrap/src/test/java/com/learningplatform/bootstrap/http`, because
  they start the whole system. Run them with `mvn -pl bootstrap -am test`.
