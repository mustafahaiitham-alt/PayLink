# Design Patterns

Each entry records the problem, the original approach, the improved approach,
an AI prompt summary, a critique, and the final code location.

## 1. Layered Architecture

- **Problem:** HTTP handling, payment rules, and persistence should not be
  coupled in one class.
- **Before:** A controller would need to perform fee calculations, status
  changes, and SQL directly.
- **After:** Controllers delegate to services; repository and JDBC layers
  handle persistence.
- **AI prompt:** "Implement PayLink payment lifecycle in Spring using the
  repository's existing layered structure; keep controllers thin."
- **Critique:** Layering improves separation, but some services still mix
  persistence and orchestration. Further extraction should be driven by
  tests rather than adding abstractions without need.
- **Final code:** `PaymentController`, `PaymentService`,
  `PaymentRepository`.

## 2. Adapter

- **Problem:** Billers use different protocols and should be replaceable
  without changing payment lifecycle code.
- **Before:** Payment code could contain biller-specific branches.
- **After:** `BillerAdapter` provides a common inquiry/payment/status
  contract; ElectroCo, AquaCo, and TopUpNet implement it.
- **AI prompt:** "Create one adapter interface for multiple billers and
  keep each protocol-specific response behind the interface."
- **Critique:** The current adapters are deterministic simulations, not
  real REST/SOAP clients. They prove the boundary but not wire-level
  interoperability.
- **Final code:** `BillerAdapter`, `ElectroCoAdapter`, `AquaCoAdapter`,
  `TopUpNetAdapter`.

## 3. Factory

- **Problem:** Callers should not instantiate or branch over concrete
  adapter classes.
- **Before:** Call sites could use repeated `if/else` statements by biller.
- **After:** `BillerAdapterFactory` selects the registered adapter by code
  and rejects unknown codes.
- **AI prompt:** "Select the BillerAdapter implementation by biller code
  using Spring-injected implementations; reject unsupported codes."
- **Critique:** This keeps selection in one place. Dynamic plug-ins or
  runtime catalog-based discovery are not implemented.
- **Final code:** `BillerAdapterFactory`.

## 4. State Machine

- **Problem:** Unchecked payment status assignments can allow invalid
  transitions and duplicate money movements.
- **Before:** Any state could be assigned without validating its predecessor.
- **After:** `PaymentStatus.canTransitionTo` defines permitted transitions;
  `PaymentService.transitionStatus` validates and audits changes.
- **AI prompt:** "Enforce the PayLink payment state graph and reject invalid
  transitions while recording status history."
- **Critique:** The explicit graph is testable, but callbacks and retries
  need production-grade concurrency locking and idempotent ledger
  constraints.
- **Final code:** `PaymentStatus`, `PaymentService`.

## 5. Repository

- **Problem:** SQL mapping should be centralized instead of scattered
  through controllers and domain orchestration.
- **Before:** A service could issue SQL and map every payment query itself.
- **After:** `PaymentRepository` owns payment lookups, inserts, updates,
  status history, and payment audit persistence.
- **AI prompt:** "Extract payment SQL and row mapping behind a repository
  while preserving the JdbcTemplate patterns already used in the project."
- **Critique:** This is a focused extraction. Other catalog and audit
  services still use `JdbcTemplate` directly and could be separated later.
- **Final code:** `PaymentRepository`.

## 6. Strategy

- **Problem:** Notification delivery uses different channels, each with its
  own provider behavior.
- **Before:** Without a provider strategy, channel-specific rules would be
  embedded as branches in the notification service.
- **After:** `NotificationProvider` defines the channel contract;
  `NotificationService` selects the matching provider at delivery time.
- **Critique:** This keeps channel behavior replaceable, but current
  providers are local simulations rather than external SMS, email, or push
  integrations.
- **Final code:** `NotificationProvider`, `NotificationService`,
  `SmsNotificationProvider`, `EmailNotificationProvider`,
  `PushNotificationProvider`.

## Pattern-to-code map

| Pattern | Code locations |
|---|---|
| Adapter | `service/BillerAdapter`, `service/*CoAdapter`, `service/TopUpNetAdapter` |
| Factory | `service/BillerAdapterFactory` |
| State | `entity/PaymentStatus`, `service/PaymentService` |
| Repository | `repository/PaymentRepository` |
| Strategy | `service/NotificationProvider`, `service/NotificationService`, `service/*NotificationProvider` |

The existing prompt-log and prompt wording are intentionally unchanged.
