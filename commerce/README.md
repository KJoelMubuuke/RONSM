# Commerce

Buying premium resources: the purchase record, server-side payment verification, failed/pending/cancelled payments, safe retries, transaction history, refunds and sales reports.

## Main parts

- `domain.PaymentStatus` — the status rules of SRS 12.3 (assumption A-21)
- `domain.Purchase` — what was bought, at what price, with which transaction reference (FR-050)
- `PurchaseService` — initiate, submit payment, re-check, cancel, receipt, history (SRS 12.1, 12.2)
- `TransactionAdminService` — all transactions, refunds, sales report (SRS 4.3)
- `application.port.PaymentGateway` — asks the provider whether money arrived; `infrastructure.FakePaymentGateway` stands in for it, and is also the web checkout's test provider (A-38): `start` begins a pending payment, `settle` says once how it ended
- Event: `PurchaseCompleted`

## Facts

- **Depends on:** shared-kernel, content, entitlements
- **SRS:** SRS 6.5, 6.8, 7.2, 10.3, 12; assumptions A-20 to A-27
- **Tests:** `mvn -pl commerce -am test`; every test is listed in [docs/TDD.md](../docs/TDD.md)

## Packages

```
com.learningplatform.commerce
├── api              used by other modules
├── domain           business rules
├── application      use cases
│   └── port         interfaces the use cases need
└── infrastructure   in-memory implementations of the ports
```
