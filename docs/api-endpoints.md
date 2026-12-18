# PayLink API Reference

The REST API runs on port `8080`. JSON request bodies are used unless noted.
The inventory below describes implemented routes; it does not imply
production authentication, role authorization, or production-ready external
integrations.

## Health and Wallet

| Method | Path | Purpose |
|---|---|---|
| GET | `/` | Application greeting |
| GET | `/health` | Application and PostgreSQL readiness |
| GET | `/api/customers/demo` | List passwordless demo customer accounts |
| POST | `/api/customers/register` | Register a demo customer (`displayName`) and open its account |
| GET | `/api/customers/demo-session` | Return the selected customer session |
| POST | `/api/customers/demo-session` | Select a demo customer (`customerId`) |
| DELETE | `/api/customers/demo-session` | Sign out of the selected demo customer |
| POST | `/api/wallets` | Get or create the selected customer's BASIC wallet |
| GET | `/api/wallets/users/{userId}` | Find the selected customer's wallet |
| GET | `/api/wallets/{walletId}/balance` | Return owned wallet's available and held balances |
| GET | `/api/wallets/{walletId}/transactions` | Read owned wallet's ledger history |
| POST | `/api/wallets/{walletId}/topups` | Record a top-up for the selected customer |

## Payments and Support

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/payments` | Initiate a payment using an idempotency key |
| GET | `/api/payments/{reference}` | Get payment |
| GET | `/api/payments/search/{reference}` | Search payment by reference |
| GET | `/api/payments/{reference}/history` | Read status history |
| GET | `/api/payments/{reference}/audit` | Read payment audit entries |
| POST | `/api/payments/{reference}/process` | Apply a biller outcome (`outcome`) |
| POST | `/api/payments/{reference}/submit` | Submit a held payment through its biller adapter |
| POST | `/api/payments/{reference}/retry` | Retry an eligible Unknown payment |
| POST | `/api/payments/{reference}/refund` | Release held funds for a failed payment |

## Billers and Inquiry

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/billers` | List billers |
| POST | `/api/billers` | Add a biller |
| PUT | `/api/billers/{id}` | Update a biller |
| GET | `/api/billers/{code}/services` | List active biller services |
| POST | `/api/billers/{code}/services` | Add a service |
| PUT | `/api/billers/services/{serviceId}` | Update or disable a service |
| POST | `/api/billers/{code}/inquire` | Inquire using `billReference` and bill fields |
| POST | `/api/callbacks/topupnet` | Apply a TopUpNet result callback |

## Admin and Agent

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/admin/fees` | Update a biller fee |
| POST | `/api/admin/fees/promotion` | Set a fee-free promotion interval |
| POST | `/api/admin/limits` | Update daily account-type limit |
| POST | `/api/admin/accounts/unblock` | Unblock a wallet |
| POST | `/api/admin/accounts/block` | Temporarily block a wallet |
| POST | `/api/admin/accounts/verification` | Update a wallet verification level |
| GET | `/api/admin/daily-totals` | Read daily payment, fee, commission, and failure totals |
| POST | `/api/agents/{agentWalletId}/payments` | Initiate a customer payment through an agent |
| POST | `/api/agents/{agentWalletId}/payments/{paymentReference}/commission` | Process agent commission |

## Reconciliation and Mock Biller APIs

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/reconciliation` | Compare the biller outcome with PayLink state |
| POST | `/api/reconciliation/settlement` | Import settlement CSV (`paymentReference,billerStatus`) |
| GET | `/api/reconciliation/report` | Read reconciliation differences |
| GET | `/mock/{biller}/inquire` | Mock inquiry response |
| POST | `/mock/electroco/pay` | Mock ElectroCo payment |
| POST | `/mock/aquaco/pay` | Mock AquaCo payment |
| POST | `/mock/topupnet/pay` | Mock TopUpNet payment/callback scenario |

**Implemented endpoint count: 45.** The count includes health/root, customer,
wallet, payment, biller, callback, admin, agent, reconciliation, and
mock-biller routes.

The ElectroCo adapter uses the local v2 contract: `meterId`, integer
`dueAmountPiasters`/`amountPiasters`, and an HMAC-SHA256 signature. The
adapter maps inquiry amounts back to EGP before returning the common API
response. Configure the signing secret through
`ELECTROCO_V2_SIGNING_SECRET`.

## Example payment request

```json
{
  "walletId": 10,
  "idempotencyKey": "customer-request-001",
  "billerCode": "AQUACO",
  "billReference": "METER-1001",
  "amount": "80.00"
}
```

## Example outcome/callback

```json
{
  "outcome": "REJECTED"
}
```

## Demo account and API limitations

- Invalid request values return HTTP 400, and requests that conflict with
  current payment or wallet state return HTTP 409 with a reason message.
- Demo customer accounts have no passwords. The selected customer is stored
  in an HTTP session, and customer wallet/payment routes verify wallet
  ownership to keep demo accounts separate. This is a local demonstration
  boundary, not authentication: anyone able to use the demo can select
  another listed customer.
- Role strings such as `ADMIN`, `AGENT`, and `SUPPORT` are audit metadata,
  not authenticated identities. Production authentication and role-based
  authorization are not implemented.
- Biller adapters and notification providers are deterministic local mocks.
- Notifications are internal service operations; no public notification
  management endpoint is currently exposed.
- RabbitMQ is provisioned in Compose, while notification/reconciliation
  events currently persist to database tables rather than being consumed
  from RabbitMQ.
