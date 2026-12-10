# K6 Lifecycle Decision Service

## Scope and decision semantics

The service creates a persisted assessment and returns a deterministic ranking of lifecycle options. The current screening model considers product age and condition. It supports repair, continue using, replace, sell, exchange/trade-in, refurbish, resale, donate, recycle and parts recovery.

**Important limitation:** condition/age screening scores are not currency values, market valuations, repair estimates or safety certifications. The service does not invent resale prices or exchange offers. A financial recommendation requires actual repair estimates, replacement prices, historical repair/maintenance costs, remaining useful life and sourced resale/trade-in/refurbishment/recycling values. Safety and donation eligibility require inspection.

## API

- `POST /api/v1/lifecycle-assessments` — create an assessment.
- `GET /api/v1/lifecycle-assessments/{id}` — retrieve an assessment.
- `GET /actuator/health` — health.

Create request:

```json
{
  "productId": "11111111-1111-4111-8111-111111111111",
  "customerId": "22222222-2222-4222-8222-222222222222",
  "repairRequestId": null,
  "conditionScore": 72,
  "ageYears": 4
}
```

Condition is 0–100; age is non-negative. The response returns feasible/infeasible options sorted by screening score, highest first. Scores are heuristic comparison scores and must not be displayed as monetary amounts.

## Current integrations and explicit blockers

### Product Service

The Product Service README documents authenticated `GET /api/products/{productId}` and `GET /api/products/{productId}/passport`, with ownership enforced using the JWT `userId` claim. However, it does not publish a machine-readable response schema or a service-to-service OAuth2 contract for Lifecycle Service. The current K6 API accepts product/customer IDs and condition/age directly; it does not claim to verify ownership or retrieve authoritative product facts. Product integration remains blocked pending a jointly approved internal API/authentication contract.

### Quotation Service

Quotation Service documents `GET /api/v1/quotations?repairRequestId={id}` and `GET /api/v1/quotations/{id}`, but the current K6 request does not have an agreed repair-estimate selection rule, currency policy, or ownership/authentication propagation contract. A quotation must not be selected or treated as a repair estimate without those decisions. Integration remains pending.

### AI Service

AI Service currently documents quotation analysis and document extraction, but no lifecycle-explanation endpoint. Its internal APIs currently use a development-only shared token, not production OAuth2. Lifecycle AI explanation integration is pending an agreed endpoint, request/response schema, authentication and source/estimate labelling. The deterministic engine remains authoritative; AI must explain, not calculate or change rankings.

## Verification status

The automated CI workflow runs Java 21 Maven verification, validates Compose configuration and builds the Docker image. CI does not perform a live cross-service integration or a live model call. Local Docker/Postman execution must be recorded separately from CI results.

## Local run

```bash
mvn -B clean verify
docker compose up --build --detach
curl http://localhost:8087/actuator/health
```
