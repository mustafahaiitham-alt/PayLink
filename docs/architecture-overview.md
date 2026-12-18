# Architecture Overview

PayLink is a layered Spring Boot monolith backed by PostgreSQL. REST
controllers translate HTTP requests, services apply payment and wallet
rules, repositories use JDBC, and Flyway migrations define persistent
state. The system uses `BigDecimal` for monetary values.

## Request and data flow

1. Wallet and payment controllers accept requests and delegate to services.
2. Payment processing checks idempotency and fraud velocity, calculates a
   fee, creates a payment, and asks `WalletService` to append a funds-hold
   ledger entry.
3. Payment status changes are constrained by `PaymentStatus` and recorded
   in `payment_status_history` and `payment_audit_logs`.
4. Confirmed outcomes commit held funds; failed outcomes release held funds.
   Unknown outcomes retain the hold for later resolution.
5. Biller adapters are selected through `BillerAdapterFactory`; the current
   adapters return local simulated responses.
6. Notification attempts, callback events, reconciliation results, and
   administration actions are persisted in PostgreSQL.

## Persistence

Flyway migrations V1–V7 create wallets, ledger entries, payment state and
audit history, fee/limit configuration, fraud tracking, biller catalog,
notifications, and reconciliation tables. Ledger entries are the source of
truth for available and held balances.

## Resilience boundaries and current limitations

- A PostgreSQL transaction groups the status and ledger updates for a
  payment lifecycle operation.
- Notification provider failures are isolated from the outcome by retrying
  and persisting delivery status. Providers currently simulate delivery.
- RabbitMQ is present in Docker Compose but the application does not yet
  publish/consume through it. The database event tables are not yet a
  complete transactional outbox worker.
- External biller protocols are represented by adapter contracts and
  deterministic mocks; no external credentials/endpoints are configured.
- The REST API currently has no authentication/authorization layer.

## Main packages

| Package | Responsibility |
|---|---|
| `controller` | REST API and mock endpoints |
| `service` | Payment, wallet, fee, fraud, biller, notification, and reconciliation logic |
| `repository` | JDBC payment persistence |
| `entity` | Domain and persistence models |
| `db/migration` | Versioned PostgreSQL schema |
| `test` | Unit and database-backed integration tests |
