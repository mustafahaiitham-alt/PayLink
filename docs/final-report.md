# PayLink Phase 2 Final Report

## System overview

PayLink is a Spring Boot modular monolith backed by PostgreSQL and Flyway.
The wallet ledger is the source of truth for balances. Payment requests
enforce idempotency, fraud velocity limits, daily limits, fees, state
transitions, audit history, and holds before biller submission. The browser
demo at `/` registers or selects a passwordless demo customer, shows that
customer's available/held balances and ledger history, and supports top-ups,
bill inquiries, and payments through mock adapters. Customer wallet and
payment requests are scoped to the selected server-side demo session.

The REST API is documented through SpringDoc/OpenAPI at `/swagger-ui.html`.
The local application exposes 45 routes covering demo customers, wallets,
payments, billers, admin, agents, callbacks, reconciliation, and mock biller
operations.

## Integrations and ElectroCo v2 change

ElectroCo, AquaCo, TopUpNet, SMS, email, and push use deterministic local
mocks. TopUpNet acknowledgements remain pending until its callback is
processed. Notification and reconciliation events are written to a
transactional database outbox and published to RabbitMQ in the Compose
stack; dedicated consumers process the respective queues. Unknown biller
payments are re-queried by the scheduled retry worker.

The project brief does not define ElectroCo v2 field names or its signing
algorithm. For this local mock, the adapter uses `meterId`, piaster integer
amounts, and an HMAC-SHA256 signature over a canonical v2 request. Its
common adapter response remains denominated in EGP. The v2-specific protocol
mapping is isolated in `ElectroCoAdapter`; the rest of the payment lifecycle
uses the existing biller adapter contract. The local signing secret is
configurable and must be replaced for any external deployment.

## Patterns and architecture

The implementation applies Adapter and Factory for biller integrations,
State for payment transitions, Strategy for notification providers, and
Repository for payment persistence. The service/controller/repository
separation is the layered architecture. Additional pattern notes and code
locations are in [Design Patterns](design-patterns.md).

The system remains a modular monolith for payment and wallet consistency.
Notifications and reconciliation are asynchronous consumers, with a
transactional outbox to avoid losing events between PostgreSQL commits and
RabbitMQ publication. See the [ADRs](adr/) for the alternatives and trade
offs.

## Verification

`mvn clean verify` passed on 2026-12-18: **56 tests, 0 failures, 0 errors**.
The test database validated and applied Flyway migrations through V11. The
latest `mvn test checkstyle:check` run passed **57 tests** after adding the
payment endpoint regression test.
JaCoCo reports 80.3% combined line coverage on the gated domain classes
(PaymentService, FeeCalculator, and PaymentStatus; 233/290 lines).
`mvn checkstyle:check` passed with no violations.

Automated tests cover payment idempotency and transitions, the pending
TopUpNet callback, wallet concurrency, AquaCo rejection/refund,
notification delivery retries and final undelivered status, ElectroCo v2
signatures and piaster conversion, settlement mismatch reporting, and
demo-customer wallet/payment ownership.

## Deployment and limits of this report

The Compose stack includes the application, PostgreSQL, and RabbitMQ.
The Phase 2 Actions workflow builds, tests, checks style, uploads coverage,
builds the image, and deploys from `main` to a self-hosted Windows runner
with a health check and rollback step. That deployment job requires a
configured runner and repository secrets; it was not run from this
workspace. The load-test script targets 100 requests per second, but no
measured benchmark is claimed.

The supplied working tree contains the prior commit history, including a
test/fix/refactor sequence for notification retry persistence. The history
does not establish three separate failing-test-first feature sequences, so
this report does not claim that threshold is proven. Demo customer selection
has no password and is not production authentication; administrative role
authorization remains unimplemented. Mock providers and adapters are not
production integrations.

The 8-minute demo video is intentionally left to the student. The Phase 1
requirements, design diagrams, and prompt log were not edited.
