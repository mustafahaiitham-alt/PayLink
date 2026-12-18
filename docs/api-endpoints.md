# PayLink API Reference

The REST API runs on port `8080`. JSON request bodies are used unless noted.
The inventory below describes implemented routes; it does not imply
authentication, authorization, or production-ready external integrations.

## Health and Wallet

| Method | Path | Purpose |
|---|---|---|
| GET | `/` | Application greeting |
| GET | `/health` | Application and PostgreSQL readiness |
| POST | `/api/wallets` | Create wallet (`userId`, `accountType`) |
| GET | `/api/wallets/users/{userId}` | Find wallet for user |
| GET | `/api/wallets/{walletId}/balance` | Return available and held balances |
| POST | `/api/wallets/{walletId}/topups` | Record a top-up |

## Payments and Support

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/payments` | Initiate a payment using an idempotency key |
| GET | `/api/payments/{reference}` | Get payment |
| GET | `/api/payments/search/{reference}` | Search payment by reference |
| GET | `/api/payments/{reference}/history` | Read status history |
| GET | `/api/payments/{reference}/audit` | Read payment audit entries |
| POST | `/api/payments/{reference}/process` | Apply a biller outcome (`outcome`) |
| POST | `/api/payments/{reference}/retry` | Retry an eligible Unknown payment |
| POST | `/api/payments/{reference}/refund` | Release held funds for a failed payment |

## Billers and Inquiry

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/billers` | List billers |
| POST | `/api/billers` | Add a biller |
| PUT | `/api/billers/{id}` | Update a biller |
| GET | `/api/billers/{code}/services` | List active biller services |
| POST | `/api/billers/{code}/inquire` | Inquire using `billReference` and bill fields |
| POST | `/api/callbacks/topupnet` | Apply a TopUpNet result callback |

## Admin and Agent

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/admin/fees` | Update a biller fee |
| POST | `/api/admin/fees/promotion` | Set a fee-free promotion interval |
| POST | `/api/admin/limits` | Update daily account-type limit |
| POST | `/api/admin/accounts/unblock` | Unblock a wallet |
| POST | `/api/agents/{agentWalletId}/payments` | Initiate a customer payment through an agent |
| POST | `/api/agents/{agentWalletId}/payments/{paymentReference}/commission` | Process agent commission |

## Reconciliation and Mock Biller APIs

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/reconciliation` | Compare the biller outcome with PayLink state |
| GET | `/mock/{biller}/inquire` | Mock inquiry response |
| POST | `/mock/electroco/pay` | Mock ElectroCo payment |
| POST | `/mock/aquaco/pay` | Mock AquaCo payment |
| POST | `/mock/topupnet/pay` | Mock TopUpNet payment/callback scenario |

**Implemented endpoint count: 31.** This includes 2 health/root, 4 wallet,
8 payment, 6 biller/callback, 4 admin, 2 agent, 1 reconciliation, and
4 mock-biller routes.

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

## Known API limitations

- Role strings such as `ADMIN`, `AGENT`, and `SUPPORT` are audit metadata,
  not authenticated identities. Authentication and authorization are not
  implemented in this release.
- Biller adapters and notification providers are deterministic local mocks.
- Notifications are internal service operations; no public notification
  management endpoint is currently exposed.
- RabbitMQ is provisioned in Compose, while notification/reconciliation
  events currently persist to database tables rather than being consumed
  from RabbitMQ.
