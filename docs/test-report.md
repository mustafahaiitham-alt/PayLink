# Test Report

## Automated coverage gate

JaCoCo measures line coverage for the payment lifecycle, fee calculator,
and payment status state machine. `mvn verify` enforces a combined minimum
of 70% for these domain classes and writes HTML/XML output under
`target/site/jacoco/`.

## Focused unit and integration tests

| Suite | Coverage |
|---|---|
| `PaymentDomainTest` | Idempotency, holds/commits/refunds, callbacks, unknown retries, transitions, accepted async payments |
| `FeeCalculatorTest` | Fixed, percentage/minimum, tiered, promotion, and invalid input |
| `PaymentStatusTest` | Allowed and rejected lifecycle transitions |
| `NotificationRetryIntegrationTest` | Retry success and undelivered after three failures |
| `BillerAdapterTest` | Adapter selection, protocols, ElectroCo v2 signatures and piasters |
| `WalletServiceTest` | Ledger-derived balances, holds, limits, releases, commits, audit |
| `WalletConcurrencyIntegrationTest` | Concurrent holds cannot overspend a wallet |
| `AquaCoRejectionIntegrationTest` | Rejected payment releases held funds and persists SMS |
| `FraudVelocityIntegrationTest` | Sixth request persists the ten-minute account block |
| `ReconciliationIntegrationTest` | Settlement CSV mismatch is reported and queued |
| `DemoCustomerAccountIntegrationTest` | Demo sessions can access only their own wallet and payment |

## Validation record (2026-12-18)

`mvn clean verify` passed against PostgreSQL 17: **56 tests, 0 failures,
0 errors**. Flyway validated and applied migrations through V11. The
latest `mvn test checkstyle:check` run passed **57 tests** after adding the
payment endpoint regression test.
JaCoCo reported **80.3% combined line coverage** for `PaymentService`,
`FeeCalculator`, and `PaymentStatus` (233 covered lines of 290).
`mvn checkstyle:check` passed with no violations.

The k6 script is configured for a constant arrival rate of 100 payment
requests per second for one minute. It has not been run as a benchmark, so
no throughput or latency result is claimed.
