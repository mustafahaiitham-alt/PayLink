# Architecture Overview

PayLink is a layered Spring Boot monolith backed by PostgreSQL. REST
controllers translate HTTP requests, services apply payment and wallet
rules, repositories use JDBC, and Flyway migrations define persistent
state. The system uses `BigDecimal` for monetary values.

## Request and data flow

1. Wallet and payment controllers accept requests and delegate to services.
2. Demo customers register or select a passwordless local account. The
   selected identity is stored in an HTTP session; wallet and payment
   controllers check that requested wallet/payment records belong to it.
3. Payment processing checks idempotency and fraud velocity, calculates a
   fee, creates a payment, and asks `WalletService` to append a funds-hold
   ledger entry.
4. Payment status changes are constrained by `PaymentStatus` and recorded
   in `payment_status_history` and `payment_audit_logs`.
5. Confirmed outcomes commit held funds; failed outcomes release held funds.
   Unknown outcomes retain the hold for later resolution.
6. Biller adapters are selected through `BillerAdapterFactory`; the current
   adapters return local simulated responses. ElectroCo v2 field mapping,
   piaster conversion, and HMAC request signing are isolated in its adapter.
7. Notification and reconciliation events are recorded with their business
   transactions in a PostgreSQL outbox, published to RabbitMQ, and handled
   by separate queue consumers.

## Persistence

Flyway migrations V1–V11 create customer accounts, wallets, ledger entries, payment state and
audit history, fee/limit configuration, fraud tracking, biller catalog,
notifications, reconciliation, top-up idempotency, and the transactional
event outbox. Ledger entries are the source of truth for available and held
balances.

## Resilience boundaries and current limitations

- A PostgreSQL transaction groups the status and ledger updates for a
  payment lifecycle operation.
- Notification provider failures are isolated from the payment outcome;
  delivery attempts are persisted and retried before an undelivered status.
  Providers currently simulate delivery.
- RabbitMQ publication is performed from the transactional outbox. The
  notification and reconciliation consumers are enabled in Compose; broker
  publication failures remain queued for retry.
- External biller protocols are represented by adapter contracts and
  deterministic mocks; no external credentials/endpoints are configured.
- Demo customer selection is passwordless and must not be used as real
  authentication. Administrative and support role authorization is not
  implemented.

## Main packages

| Package | Responsibility |
|---|---|
| `controller` | REST API and mock endpoints |
| `service` | Payment, wallet, fee, fraud, biller, notification, and reconciliation logic |
| `repository` | JDBC payment persistence |
| `entity` | Domain and persistence models |
| `db/migration` | Versioned PostgreSQL schema |
| `test` | Unit and database-backed integration tests |
