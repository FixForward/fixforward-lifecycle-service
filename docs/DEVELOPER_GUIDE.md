# Lifecycle Service Developer Guide

## Lifecycle rules and values

The calculation is deterministic and does not infer market prices. The request supplies monetary estimates in one ISO 4217 currency. When `repairRequestId` is supplied, Product Service verifies ownership and Quotation Service supplies the lowest `SUBMITTED` quotation in the requested currency as the repair cost; otherwise `repairCost` is supplied directly.

Assessments created before the currency field was introduced retain a null currency because their original monetary values had no recorded currency; new assessment requests always require an explicit currency.

The comparison value formulas are:

| Option | Net value |
| --- | --- |
| Repair | Replacement cost minus repair cost |
| Replace | Negative replacement cost |
| Sell | As-is sale value |
| Exchange | Exchange credit minus replacement cost |
| Refurbish | Negative refurbishment cost |
| Resale | Refurbished resale value minus refurbishment cost |
| Recycle | Supplied recycling recovery value; zero when omitted |
| Parts recovery | Supplied parts recovery value |

Feasible options rank before infeasible options, then by net value descending, then by a stable option-type order. Defaults are configurable: repair condition 35/100 and repair cost at most 70% of replacement cost; sell 45/100; exchange 40/100; refurbish 25/100; resale 50/100; parts recovery at or below 50/100. These baseline thresholds are product-policy defaults, not independently validated environmental or financial advice.

## API

All lifecycle endpoints require an Identity-issued customer JWT. The service derives `customerId` from the signed `userId` claim; clients cannot choose an owner. The raw validated customer token is passed to Product and Quotation Services so their existing ownership checks remain authoritative. AI Service receives a separate short-lived client-credentials token, limited to `lifecycle.explanation.write`.

### Create an assessment

`POST /api/v1/lifecycle-assessments`

```json
{
  "productId": "cccccccc-cccc-4ccc-8ccc-cccccccccccc",
  "repairRequestId": "dddddddd-dddd-4ddd-8ddd-dddddddddddd",
  "conditionScore": 80,
  "ageYears": 2,
  "currency": "EUR",
  "replacementCost": 500.00,
  "sellValue": 150.00,
  "exchangeCredit": 50.00,
  "refurbishmentCost": 100.00,
  "refurbishedResaleValue": 220.00,
  "recyclingValue": 20.00,
  "partsRecoveryValue": 40.00
}
```

`repairRequestId` and `repairCost` are mutually exclusive. If a repair request is supplied, the submitted quotation is authoritative. If no submitted quotation in the requested currency is available, repair is marked infeasible rather than assigned an invented cost. Monetary values must be non-negative, have at most two decimals, and use the same currency.

The response contains the assessment ID, ranked options, each option's feasibility and net value, and an advisory AI explanation. The deterministic calculation remains authoritative; if a required downstream service or AI explanation is unavailable, the request fails explicitly and no assessment is stored.

### Retrieve or list

```http
GET /api/v1/lifecycle-assessments/{assessmentId}
GET /api/v1/lifecycle-assessments
```

An assessment owned by another customer returns 404.

### Errors

- `400`: invalid request or incompatible monetary fields.
- `401` / `403`: invalid token or missing customer role.
- `404`: product, repair request, or customer-owned assessment not found.
- `502`: Product, Quotation, or AI Service failed.
- `503`: lifecycle-to-AI OAuth2 client credentials are not configured.

## Local setup and deployment

Copy `.env.example` to `.env` and set `DB_PASSWORD`, `LIFECYCLE_OAUTH2_CLIENT_ID`, and `LIFECYCLE_OAUTH2_CLIENT_SECRET`. Register the same OAuth2 client ID/secret in Identity Service with the `lifecycle.explanation.write` scope. Configure Identity OAuth2 with real RSA keys and the agreed issuer/audience; do not use placeholder keys or secrets.

Set service URLs to reachable endpoints:

- Product Service: `PRODUCT_SERVICE_BASE_URL` (default host port 8082)
- Quotation Service: `QUOTATION_SERVICE_BASE_URL` (default host port 8085)
- AI Service: `AI_SERVICE_BASE_URL` (default host port 8084)
- Identity JWKS/token URLs: `IDENTITY_JWKS_URI` and `IDENTITY_TOKEN_URI`
- Signed token issuer: `IDENTITY_ISSUER`

The API Gateway forwards `/api/v1/lifecycle-assessments` and its subpaths to Lifecycle Service. Set `LIFECYCLE_SERVICE_URI` on the gateway to the service URL visible from the gateway's deployment network; customer authorization is validated by Lifecycle Service.

Then run:

```powershell
mvn -B clean verify
docker compose config
docker compose up --build --detach
docker compose ps
Invoke-RestMethod http://localhost:8087/actuator/health/readiness
```

Stop the service with `docker compose down`; keep the database volume unless you intentionally want to erase local data. The Docker Compose stack contains Lifecycle Service and PostgreSQL; Product, Quotation, AI, and Identity must be separately deployed and reachable.

## Postman

Import `postman/FixForward-Lifecycle-Service.postman_collection.json` and `postman/FixForward-Lifecycle-Service.local.postman_environment.json`. Set `customerToken` to a valid customer access token, then run the collection. It checks health, creates an assessment, and reads it back.

## Operational notes

- Flyway owns schema changes; add a new migration for future schema updates.
- AI output is advisory and not saved if generation fails.
- Do not log bearer tokens, monetary request payloads, AI prompts, or provider responses.
- `.env` is ignored by Git. Never commit secrets.
