# Deployment, Operations, and Quality Analysis

## Local Compose

1. Copy `.env.example` to `.env` and use only local-development credentials.
2. Run `docker compose up --build`.
3. Check `http://localhost:8080/health`; the endpoint also queries PostgreSQL.
4. Stop with `docker compose down`. The named PostgreSQL volume is retained.

The Compose stack starts the app, PostgreSQL, and RabbitMQ and includes
health checks. RabbitMQ is provisioned but is not currently consumed by
application code.

For versioned local deployment and rollback, use
`scripts/deploy-local.ps1` and `scripts/rollback-local.ps1`. Deploying a new
Git commit creates a commit-tagged image and leaves previous local tags
available. Provide `.env` before running either script.

## CI/CD pipeline

GitHub Actions runs Maven verification (unit and database integration
tests, JaCoCo coverage gate), Checkstyle, and a Docker image build for push
and pull-request events. It uploads the JaCoCo HTML/XML report as an
artifact. This pipeline builds but does not publish or deploy images;
registry credentials and a target environment have not been configured.

## Rollback

Images should be tagged with immutable Git commit IDs. Keep the previous
image locally or in a registry before deploying the new one. To roll back
to a locally available image:

```powershell
.\scripts\rollback-local.ps1 -ImageTag <previous-commit-sha>
```

If the old image is not present locally, pull it from the configured
registry first. Database migrations are forward-only; an application
rollback does not reverse a migration. Back up PostgreSQL and use a
reviewed forward repair migration when schemas have changed.

## Deployment options comparison

| Option | Cost profile | Scaling | Risks / trade-offs |
|---|---|---|---|
| Local Docker Compose | Lowest infrastructure cost; developer hardware and maintenance time | Single machine; manual horizontal scaling | Single-host failure, local secrets/data loss, limited availability |
| Cloud VM | Fixed VM/storage/network charges; predictable baseline | Manual or scripted VM scaling | OS patching, backups, networking, and availability are team-managed |
| Managed containers | Per-resource or per-request cost; can scale down/up with demand | Simplest autoscaling and rollout primitives | More platform complexity, vendor-specific services, and potentially variable cost |

No monetary estimates are stated because provider, region, workload,
retention, and availability targets have not been chosen.

## Performance, availability, modifiability

- **Performance:** k6 is configured for a constant arrival rate of 100
  payment API requests per second for one minute. No benchmark result is
  claimed until it has been run against the intended environment with a
  funded test wallet and zero dropped iterations.
- **Availability:** Local Compose health checks detect app/database/
  RabbitMQ readiness, but Compose is single-host and provides no
  high-availability guarantee. External biller calls are not yet real.
- **Modifiability:** `BillerAdapter` and its factory isolate provider
  behavior; a true new provider still needs an adapter bean plus catalog
  and fee configuration.

## Deployment limitations

There is no automated production deployment, registry push, rollback
automation, secret management, or migration rollback. Do not deploy this
project to a public environment without authentication, authorization,
provider integrations, secret handling, and operational review.
