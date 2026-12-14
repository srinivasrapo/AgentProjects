# Quick Commerce

A Java 21 / Spring Boot 3 implementation starter based on the **Enterprise Quick Commerce Architecture Handbook**. It is organized as a modular monolith so the critical customer journey runs locally while bounded-context seams remain clear for later extraction into independently deployed services.

## What works

- Product, category, catalog, and text search APIs
- Customer-scoped cart persistence and address book
- Checkout from server-priced cart contents (client totals are never trusted)
- Multi-warehouse stock allocation with pessimistic row locks, optimistic versions, and 15-minute reservations
- Inventory restoration on cancellation, payment failure, and unpaid-order expiry
- Idempotent checkout using a required `Idempotency-Key` and a database uniqueness constraint
- COD and online-payment order paths; HMAC-authenticated, replay-safe payment callbacks
- Coupon creation/redemption with bounded discounts, usage limits, and serialized redemption
- Guarded order-state transitions; paid orders cannot be cancelled before the refund flow
- Local role-based access, optional OIDC/JWT resource-server mode, health endpoints, and OpenAPI UI

It intentionally does not claim that every handbook microservice is already a production deployment. Gateway/discovery/config, Kafka publication from the transactional outbox, Redis, Elasticsearch, wallet provider adapters, rider assignment/routing/GPS, notifications, loyalty/referrals, recommendations, support, fraud, and analytics are integration/extraction work; see the service map below.

## Run locally

Requirements: JDK 21. Maven 3.9+ is needed for builds (or run with a Maven installation already available).

```powershell
.\mvnw.cmd spring-boot:run
```

By default the app uses a local H2 file database at `.\data\quick-commerce`. It seeds a small product catalog and stock on an empty database.

Local-only HTTP Basic accounts:

| Username | Role |
|---|---|
| `customer` | CUSTOMER |
| `admin` | ADMIN, CUSTOMER |
| `rider` | RIDER |

The local password defaults to `local-demo-only`; set `LOCAL_DEMO_PASSWORD` before starting. Do not use the local Basic-auth mode or demo password in production.

OpenAPI UI: `http://localhost:8080/swagger-ui.html`  
Health: `http://localhost:8080/actuator/health`

## Example customer flow

```powershell
$auth = 'customer:local-demo-only'
$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($auth))
$headers = @{ Authorization = "Basic $basic" }
$products = Invoke-RestMethod http://localhost:8080/api/v1/products
$productId = $products[0].id

Invoke-RestMethod -Method Put -Uri http://localhost:8080/api/v1/cart/items `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ productId = $productId; quantity = 2 } | ConvertTo-Json)

Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/checkout `
  -Headers ($headers + @{ 'Idempotency-Key' = [guid]::NewGuid().ToString() }) `
  -ContentType 'application/json' `
  -Body (@{ deliveryAddress = '12 Market Street, Bengaluru'; paymentMethod = 'COD' } | ConvertTo-Json)
```

For online payment, checkout with `"paymentMethod":"ONLINE"`. The response contains a `paymentId`; the order remains `PAYMENT_PENDING`, inventory is reserved, and payment stays `INITIATED` for 15 minutes. A payment provider adapter must send `POST /api/v1/payments/webhook` with the exact raw JSON body and `X-Signature` set to the lowercase hex HMAC-SHA256 using `PAYMENT_WEBHOOK_SECRET`. Example body:

```json
{"paymentId":"<payment-id>","transactionId":"<provider-transaction-id>","result":"SUCCESS"}
```

The customer can poll `GET /api/v1/payments/{paymentId}` and the callback is unauthenticated at the HTTP layer only because the HMAC is its authentication; rotate the local webhook secret and use the provider's native signature scheme in production.

## Main API surface

| Method | Path | Access | Purpose |
|---|---|---|---|
| GET | `/api/v1/products`, `/api/v1/categories`, `/api/v1/search?q=...` | Public | Browse and search |
| GET / POST / PUT | `/api/v1/admin/products` | ADMIN (POST/PUT) | Product management |
| GET | `/api/v1/products/{id}/inventory` | Authenticated | Warehouse stock view |
| POST | `/api/v1/admin/inventory/adjustments` | ADMIN | Receive/remove stock |
| GET / PUT / DELETE | `/api/v1/cart`, `/api/v1/cart/items` | CUSTOMER | Manage own cart |
| GET / POST / PUT / DELETE | `/api/v1/addresses` | CUSTOMER | Manage own addresses |
| GET / POST | `/api/v1/coupons` | Public / ADMIN (create) | View and create coupons |
| POST | `/api/v1/checkout` | CUSTOMER | Place an idempotent order |
| GET | `/api/v1/orders?page=0&size=20` | CUSTOMER | Paginated order history |
| GET / POST | `/api/v1/orders/{id}`, `/api/v1/orders/{id}/cancel` | CUSTOMER | Read/cancel owned orders |
| PUT | `/api/v1/admin/orders/{id}/status` | ADMIN | Advance fulfillment state |
| GET | `/api/v1/payments/{id}` | CUSTOMER | Read own payment status |
| POST | `/api/v1/payments/webhook` | HMAC signature | Process payment provider result |
| POST / PUT | `/api/v1/admin/payments/{id}/refund`, `/api/v1/admin/refunds/{id}/complete` | ADMIN | Request and record refund settlement |

## Service map and extraction seams

These are bounded contexts in this starter, not 40 separate deployed processes:

| Handbook service area | Current implementation |
|---|---|
| API Gateway, Eureka discovery, Config Server | Spring MVC/security is the local edge; deploy behind an ALB/API gateway and add discovery/config for multi-service deployment |
| Authentication, authorization, user/profile | Local Basic demo users or issuer-backed JWT; `ROLE_*` policies; customer-owned address book. OTP/social login and profile/preferences need an identity provider/provider integration |
| Product, category, catalog, search, pricing | Product/category/catalog and database text search; price is server-owned product data |
| Inventory, warehouse, allocation | Inventory by warehouse, locked stock allocation/splitting, version column, reservation release/commit |
| Cart, checkout, order, workflow | Persistent customer cart, validation, idempotency, state machine, reservation compensation |
| Payment/refund | Unique payment per order, signed idempotent webhook, pending/late-payment refund request and admin settlement record; real gateway adapters and reconciliation remain |
| Coupon/promotion | Time-bounded fixed/percentage coupons, redemption cap and one use per customer; flash sale/BOGO remain a separate promotion module |
| Delivery partner, assignment, route, tracking | Fulfillment order-state seam exists; rider registry, assignment optimization, routing and GPS ingestion remain external modules |
| Wallet, loyalty, referral | Not yet implemented; keep ledgers append-only when adding |
| Notification, email, SMS, push | Domain events are transactionally recorded to the outbox; Kafka publisher/DLQ and delivery channels remain |
| Review, recommendation, customer support | Not yet implemented |
| Fraud, analytics, reporting, audit | Not yet implemented; consume immutable domain events, never block checkout on analytics |

## Persistence and production notes

- Default profile: file-backed H2 for a one-command local demo.
- `postgres` profile: PostgreSQL connection settings via `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD`. Flyway applies the initial schema and Hibernate validates it at startup.
- The sample has no cross-service database calls: all core state is in this application database. For production, split databases by bounded context, extend the Flyway migrations with review, transactional outbox + Kafka/DLQ, Redis cart/cache, OpenSearch, Keycloak/OIDC, distributed rate limits, gateway/WAF, tracing/metrics/log aggregation, backups, and provider reconciliation.
- Order and payment changes persist transactional outbox events; no Kafka publisher/consumer or DLQ is bundled yet.
- In-memory demo user accounts and single-process scheduling are development conveniences. Multi-instance order expiry must use a distributed claim/lease or database locking strategy so workers do not process the same batch.
- The HMAC callback protects message authenticity and compares signatures in constant time. Late success after cancellation creates a refund request; production callbacks still need provider-specific replay windows, transaction reconciliation, actual refund-provider integration, and secret rotation.
- Inventory rows are pessimistically locked and versioned. Checkout and coupon use share a database transaction; an allocation failure rolls the entire order back and leaves the cart intact.
- PCI card data must never be accepted or stored here; use a payment provider token/hosted checkout. GDPR deletion/retention workflows are not implemented by the demo.

## Build and tests

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
```

Integration tests cover checkout idempotency, stock restoration/rollback, coupon single-use, payment confirmation, fulfillment, and late-success refund compensation. The test profile uses an isolated in-memory H2 database.

## Container

`docker compose up --build` runs the application with PostgreSQL. Environment variables shown in `docker-compose.yml` are local examples; override all passwords/secrets for anything shared.

The GitHub Actions workflow runs tests/package verification and builds the container. `deploy/kubernetes/quick-commerce.yaml` is a starter deployment with health probes, non-root/read-only container settings, resource requests/limits, and an HPA; provide the referenced database, identity provider, and Kubernetes Secret before applying it.
