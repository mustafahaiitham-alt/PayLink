# PayLink

PayLink is a Spring Boot bill-payment and digital-wallet backend. The local
stack uses PostgreSQL, Flyway migrations, and Docker Compose.

## Run locally

Requirements: Docker Desktop with Compose and Git.

```powershell
Copy-Item .env.example .env
docker compose up --build
```

Open `http://localhost:8080/` for the application greeting and
`http://localhost:8080/health` for the app/database health check. The
development credentials in `.env.example` are local-only; do not use them
outside a developer machine.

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

The current external biller and SMS/email integrations are deterministic
mocks. RabbitMQ is included in Compose but the application currently stores
events in PostgreSQL rather than publishing/consuming broker messages.
Authentication and authorization are not yet implemented.

## Load test

The k6 script is configured for 100 payment requests per second for one
minute. Run it against a deployed test stack with a funded test wallet:

```powershell
k6 run -e PAYLINK_LOAD_WALLET_ID=123 docs/load-test.js
```

This is a test configuration, not a reported performance result.
