# K6 secure integration contract

This document records the contracts that must be satisfied before enabling customer-scoped Product, Quotation and AI integrations.

## 1. Customer authentication

Identity customer JWTs contain:
- `userId`: the customer UUID and the authoritative ownership principal
- `roles`: role authorities such as `ROLE_CUSTOMER`
- `iss`, `aud`, `iat`, and `exp`

Lifecycle must authenticate the signature, issuer, audience and expiry, require `ROLE_CUSTOMER`, and derive the customer UUID exclusively from the verified `userId` claim. The request body must never select a customer identity.

### Signing-algorithm compatibility blocker

The Identity Service's normal JWT path issues RS256 tokens. Product Service currently configures a symmetric HS256 decoder using `JWT_SECRET`. These configurations are not interoperable. Lifecycle must not accept an unverified token, trust a caller-supplied customer UUID, or silently downgrade production verification to HS256.

Before enabling cross-service calls, the services must agree on one production trust model:
1. RS256 with Identity's published JWKS endpoint and issuer/audience validation (preferred), with Product migrated to the same verifier; or
2. HS256 only if Identity, Product and Lifecycle are explicitly configured with the same managed secret, rotation policy and issuer/audience validation.

Local development compatibility is not evidence of production OAuth2 readiness.

## 2. Product ownership

Product Service exposes `GET /api/products/{productId}/passport`. It authenticates the customer JWT and resolves the customer from the `userId` claim before returning the passport. Lifecycle must call this endpoint with the original validated customer bearer token, not a service identity and not a customer ID supplied in the request.

A successful response is the ownership proof. A 401/403/404 or transport failure must fail closed; Lifecycle must not create an assessment using caller-supplied product data.

## 3. Financial calculation input contract

The current Lifecycle create request contains only product ID, condition score and age. That is insufficient to calculate actual monetary outcomes.

The financial calculation contract must receive sourced, currency-tagged values:
- repair estimate (including currency and quote ID/source)
- replacement price (including source and observation date)
- sell/resale value or trade-in offer (including source and expiry)
- refurbishment cost and expected resale value
- recycling/parts-recovery value and processing cost
- applicable taxes/fees where the value is tax-inclusive or tax-exclusive

All monetary calculations use `BigDecimal`, a single ISO-4217 currency per assessment, explicit rounding, and no fabricated fallback prices. Missing inputs make the relevant option unevaluable rather than assigning a zero or guessed market value. Scores and estimated monetary values must be separate fields.

## 4. Quotation integration

Quotation Service currently exposes `GET /api/v1/quotations?repairRequestId=...` and returns quotation details including customerId, currency, subtotal, tax and total. Its current controller does not enforce customer ownership. Lifecycle must not treat a quotation response as customer-authorized until Quotation Service enforces the verified customer principal or an agreed authenticated internal API checks ownership.

The integration must select only quotations for the authenticated customer and requested repair request, use the submitted/valid status agreed by the product team, and reject mixed currencies. It must not infer that the first quotation is the best quotation.

## 5. AI explanation integration

AI Service exposes `POST /api/v1/quotation-analyses` protected by the prototype `X-Service-Token` filter. That token is explicitly documented in the AI source as development-only, not production OAuth2. No lifecycle explanation endpoint currently exists.

Add a dedicated lifecycle explanation request/response contract that accepts only deterministic calculation results and their evidence references. AI output is advisory text only; it must not change feasibility, financial values or deterministic ranking. The call must use production service authentication, strict timeouts and bounded retries. AI failure must leave the deterministic assessment available with an explicit explanation-unavailable status.

## 6. Required integration tests

- Missing, malformed, expired, wrong-issuer and wrong-audience JWTs are rejected.
- Non-customer roles are rejected.
- Customer A cannot retrieve Customer B's product passport or assessment.
- Product 401/403/404 and timeout fail closed.
- Quotation results are filtered to the authenticated customer and repair request.
- Mixed currencies and missing financial evidence are rejected or marked unevaluable.
- AI failure does not alter deterministic calculations or ranking.
- AI output cannot inject new options, prices, feasibility or scores.

## Current implementation boundary

The current K6 branch contains deterministic condition/age screening and persistence tests. It does not yet contain production customer authentication, authenticated Product integration, real monetary calculations, authenticated Quotation integration or lifecycle AI explanations. Those items must remain incomplete until the contracts above are implemented and verified.