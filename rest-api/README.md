# REST API

The HTTP adapter for the Flutter app and the admin dashboard (SRS 9, 15). Each controller reads the request
JSON, checks that the required fields are there, calls one use-case service and returns JSON. The business
rules stay in the modules; this module only translates between HTTP and the use cases.

Accounts is done. The other modules' endpoints come next.

## Endpoints

Bodies are JSON. After signing in, send the token on every request as `Authorization: Bearer <token>`.

| Method and path | Who | Body | Success | SRS |
|---|---|---|---|---|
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
- `accounts/`: `AuthController`, `ProfileController`, `UserAdminController` and the `ProfileJson` shape. Every
  controller is `@Transactional` (`ArchitectureTest.everyControllerRunsEachRequestInOneTransaction`).

## Facts

- **Depends on:** shared-kernel, curriculum, accounts, Spring Web MVC, Spring transactions
- **Rule:** uses only other modules' `api` and `application` packages, never `domain`, ports or adapters
  (`ArchitectureTest.theRestApiCallsUseCasesOnly`)
- **SRS:** 6.1, 7.3, 9, 15
- **Tests:** the HTTP tests live in `bootstrap/src/test/java/com/learningplatform/bootstrap/http`, because
  they start the whole system. Run them with `mvn -pl bootstrap -am test`.
