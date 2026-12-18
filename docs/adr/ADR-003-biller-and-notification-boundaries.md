# ADR-003: Biller Adapters and Asynchronous Event Consumers

- **Status:** Accepted
- **Decision:** Keep biller protocols behind `BillerAdapter`. Keep payment
  and wallet operations in the modular monolith; dispatch notification and
  reconciliation work asynchronously through RabbitMQ consumers.
- **Context:** Providers have different protocols, and notification or
  reconciliation outages must not prevent a payment transaction from
  committing. Database state and event delivery must remain recoverable.
- **Options considered:**
  1. Synchronous provider calls from payment processing. This is simpler,
     but provider latency/failure increases payment latency and risks
     coupling payment completion to notification availability.
  2. Database polling without a broker. This is durable and operationally
     simple, but couples all background work to the application database
     and provides limited consumer scaling.
  3. Direct broker publish in the payment transaction. This separates
     consumers but cannot atomically commit PostgreSQL and RabbitMQ; a
     process crash can lose or duplicate an event.
- **Trade-offs:** A transactional outbox plus RabbitMQ adds publisher,
  consumer, and duplicate-delivery handling. It preserves business changes
  if RabbitMQ is temporarily unavailable and allows notification and
  reconciliation workers to scale separately. Consumers must remain
  idempotent.
- **Implementation:** `EventOutboxService`, `EventOutboxPublisher`,
  `NotificationEventConsumer`, `ReconciliationEventConsumer`, and
  `docker-compose.yml`. Biller-specific v2 translation remains in the
  ElectroCo adapter.
