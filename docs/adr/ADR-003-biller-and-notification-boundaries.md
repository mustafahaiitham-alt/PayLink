# ADR-003: Biller Adapters and Persisted Notification Events

- **Status:** Accepted with known implementation gap
- **Decision:** Isolate biller behavior behind `BillerAdapter`; persist
  notification and reconciliation events in PostgreSQL.
- **Context:** Providers have different protocols and notification
  failures must not change a completed payment.
- **Consequences:** Provider-specific code can evolve separately and
  persisted events can be inspected. Current adapters/providers are mocks;
  RabbitMQ is provisioned but is not yet connected to a publisher/consumer.
- **Alternatives considered:** Put provider-specific branches in payment
  services or send notifications synchronously without recording attempts.
- **Follow-up:** Implement actual protocol clients and a transactional
  outbox publisher/consumer before production deployment.
