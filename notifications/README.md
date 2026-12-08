# Notifications

The user's inbox and push notifications. It reacts to events from other modules, which never depend on it.

## Main parts

- `NotificationEventHandlers` — purchase confirmations (FR-067), security alerts, new-content alerts, purchased-resource changes (SRS 6.9)
- `NotificationService` — inbox, read state, promotional opt-in, administrator announcements
- `Notifier` — the single path every notification takes: preferences → inbox → push
- `application.port.PushSender` — device delivery; `RecordingPushSender` keeps them in memory

## Facts

- **Depends on:** shared-kernel, accounts, content, commerce, entitlements
- **SRS:** SRS 6.9; assumptions A-33, A-34
- **Tests:** `mvn -pl notifications -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.notifications
(no api package: no other module calls this one)
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory implementations of the ports
```
