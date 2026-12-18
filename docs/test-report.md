# Test Report

## Automated coverage gate

JaCoCo measures line coverage for the payment lifecycle, fee calculator,
and payment status state machine. `mvn verify` enforces a combined minimum
of 70% for these domain classes and writes HTML/XML output under
`target/site/jacoco/`.

## Focused unit tests

| Suite | Coverage |
|---|---|
| `PaymentDomainTest` | Idempotency, fund hold/commit/release, callbacks, unknown retries, invalid transitions |
| `FeeCalculatorTest` | Fixed, percentage/minimum, tiered, promotion, and invalid input |
| `PaymentStatusTest` | Allowed and rejected lifecycle transitions |
| `NotificationRetryIntegrationTest` | Delivery succeeds on retry and persists `SENT` |
| `BillerAdapterTest` | Adapter selection and protocol behavior |
| `WalletServiceTest` | Ledger-derived balances, holds, limits, releases, commits, audit |

## Integration tests

`AquaCoRejectionIntegrationTest` creates a wallet and payment, applies an
AquaCo rejection, and asserts that held funds are released and an SMS
delivery record is persisted. Spring integration tests require PostgreSQL;
the GitHub Actions workflow provisions PostgreSQL 17 for them.
`WalletConcurrencyIntegrationTest` races two holds and asserts that only
one can spend the available funds.

## Validation record (2026-12-18)

`mvn verify` passed against a fresh, isolated PostgreSQL 17 instance:
**45 tests, 0 failures, 0 errors**. All seven Flyway migrations applied.
`mvn checkstyle:check`, Docker image build, and `docker compose config`
also passed. The built image started against a fresh PostgreSQL container,
applied migrations, and returned `{"status":"UP"}` from `/health`.

JaCoCo reported **79.5% combined line coverage** for the gated domain
classes (`PaymentService`, `FeeCalculator`, and `PaymentStatus`): 280
covered lines out of 352. This is not a whole-repository coverage claim.
The k6 workload is configured but has not yet been run; no throughput
result is claimed.
