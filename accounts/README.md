# Accounts

Registration, sign-in, sessions, password reset, profile choices, roles and account-deletion requests.

## Main parts

- `AuthenticationService` — register (FR-001), sign in and authenticate a session token into an `Actor` (FR-002), sign out (FR-007), password reset (FR-003)
- `ProfileService` — display name, education level, preferred subjects (FR-004 to FR-006), deletion requests (FR-008), role assignment (FR-009)
- `infrastructure.Pbkdf2PasswordHasher` — salted PBKDF2 hashing; passwords are never stored as typed
- Events: `UserRegistered`, `PasswordChanged`

## Facts

- **Depends on:** shared-kernel, curriculum
- **SRS:** SRS 6.1; assumptions A-07 to A-13
- **Tests:** `mvn -pl accounts -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.accounts
├── api              used by other modules
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory implementations of the ports
```
