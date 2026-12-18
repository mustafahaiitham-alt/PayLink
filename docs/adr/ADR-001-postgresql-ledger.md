# ADR-001: PostgreSQL and Immutable Wallet Ledger

- **Status:** Accepted
- **Decision:** Use PostgreSQL as the relational system of record and
  append-only ledger entries to represent wallet movements.
- **Context:** Payments require exact decimal arithmetic, durable history,
  concurrency controls, and auditable balance changes.
- **Consequences:** Balances are derived from ledger entries; changes use
  database transactions and wallet row locks. Queries are more involved
  than mutable balance columns, but the financial trail is explicit.
- **Alternatives considered:** Mutable available/held balance columns and
  an in-memory balance store. Both make durable audit and concurrent
  correctness harder.
