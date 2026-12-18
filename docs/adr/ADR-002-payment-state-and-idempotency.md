# ADR-002: Explicit Payment State Machine and Idempotency

- **Status:** Accepted
- **Decision:** Persist payment status and idempotency key; allow status
  changes only through the defined state transition rules.
- **Context:** Repeated requests and asynchronous biller outcomes must not
  create duplicate charges or move a payment backward arbitrarily.
- **Consequences:** Status history is auditable and duplicate keys return
  the original payment. Production concurrency still requires consistent
  locking/unique-key handling across status callbacks and ledger writes.
- **Alternatives considered:** Implicit status from ledger records, or
  accepting arbitrary status strings. These are harder to validate and
  investigate.
