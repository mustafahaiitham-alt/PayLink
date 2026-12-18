# ADR-004: Isolate ElectroCo v2 Translation in Its Adapter

- **Status:** Accepted for the local mock contract
- **Decision:** Translate ElectroCo v2 fields, amounts, and request signatures
  only inside `ElectroCoAdapter`; keep the common adapter response and payment
  lifecycle in EGP.
- **Context:** The change request replaces field names, changes amounts from
  pounds to piasters, and requires signed requests. The student brief does
  not specify exact field names or a signing algorithm, so the local mock
  needs an explicit, testable contract without presenting it as the biller's
  production protocol.
- **Options considered:**
  1. Add ElectroCo-specific conversions to controllers and payment services.
     This is direct but spreads vendor details across modules and makes later
     protocol changes riskier.
  2. Keep the existing adapter interface and normalize the v2 request and
     response inside the ElectroCo adapter. This preserves current callers
     and confines the changed contract to the integration boundary.
  3. Introduce a versioned client and a second adapter type. This is useful
     for concurrent v1/v2 traffic but adds routing and configuration not
     needed by the supplied single-version mock.
- **Trade-offs:** The mock uses HMAC-SHA256 over a canonical v2 representation
  and a configurable signing secret. A real ElectroCo client must replace
  the assumed canonical format, secret provisioning, and response fields
  with the provider's actual contract.
- **Implementation:** `ElectroCoAdapter` emits `meterId`, integer piaster
  amounts, and the request signature, while exposing normalized EGP to the
  rest of PayLink.
