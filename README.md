# PayLink

PayLink is a Spring Boot bill-payment and digital-wallet backend. The local
stack uses PostgreSQL, Flyway migrations, and Docker Compose.

## Run locally

Requirements: Docker Desktop with Compose and Git.

```powershell
Copy-Item .env.example .env
docker compose up --build
```

Open `http://localhost:8080/` for the PayLink wallet and bill-payment demo and
`http://localhost:8080/health` for the app/database health check. The
development credentials in `.env.example` are local-only; do not use them
outside a developer machine.

The demo lets you register a customer name or choose an existing demo
customer. Each customer has a separate wallet, available and held balances,
and ledger history. Demo accounts have no password and are not suitable for
real authentication or deployment.

The bill-payment form uses mock billers and demonstrates automatic refunds
when a biller rejects a payment.

Stop the stack with:

```powershell
docker compose down
```

The PostgreSQL volume is retained. To remove local database data explicitly:

```powershell
docker compose down --volumes
```

## Build and verification

```powershell
mvn clean verify
mvn checkstyle:check
```

`mvn verify` runs tests and enforces a 70% line-coverage gate over the
payment lifecycle, fee calculator, and payment state machine. Coverage
reports are written to `target/site/jacoco/`.

## API and architecture

- [API Reference](docs/api-endpoints.md)
- [Architecture Overview](docs/architecture-overview.md)
- [Design Patterns](docs/design-patterns.md)
- [Deployment and Analysis](docs/deployment-and-analysis.md)
- [Test Report](docs/test-report.md)

ElectroCo, AquaCo, TopUpNet, SMS, email, and push integrations are local
mocks. The Compose profile enables a transactional outbox publisher and
RabbitMQ consumers for notifications and reconciliation. ElectroCo's local
v2 adapter signs requests and maps amounts to piasters; configure
`ELECTROCO_V2_SIGNING_SECRET` for a non-demo deployment.
Customer wallet and payment endpoints require the selected demo-customer
session and check wallet ownership. The customer picker has no credentials;
production authentication and role-based authorization are not implemented.

## Load test

The k6 script is configured for 100 payment requests per second for one
minute. Run it against a deployed test stack with a funded test wallet:

```powershell
k6 run -e PAYLINK_LOAD_WALLET_ID=123 docs/load-test.js
```

This is a test configuration, not a reported performance result.
