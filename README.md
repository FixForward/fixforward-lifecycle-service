# FixForward Lifecycle Service

Spring Boot 4 / Java 21 service for deterministic product lifecycle assessments. It verifies product ownership, optionally uses submitted repair quotations, ranks eight lifecycle options, stores assessments in PostgreSQL, and requests advisory wording from AI Service.

## Build and tests

```powershell
mvn -B clean verify
```

Tests use H2 and mock the Product, Quotation, and AI boundaries. They do not require external service credentials or make model calls.

## Local container deployment

1. Copy `.env.example` to `.env`; set a strong local database password and the lifecycle OAuth2 client ID/secret.
2. Register the same lifecycle OAuth2 client credentials in Identity Service and enable its OAuth2 authorization server.
3. Configure the Identity issuer, JWKS endpoint, and internal-service audience to match the deployment.
4. Start Product, Quotation, AI, and Identity services at the configured base URLs.
5. Run `docker compose up --build --detach`, then verify `http://localhost:8087/actuator/health/readiness`.

The service image contains the Maven build, runs as a non-root user, and includes a readiness health check. PostgreSQL data is kept in a named volume.

## API

- `POST /api/v1/lifecycle-assessments` creates and persists an assessment.
- `GET /api/v1/lifecycle-assessments/{id}` retrieves an assessment owned by the authenticated customer.
- `GET /api/v1/lifecycle-assessments` lists the authenticated customer's assessments.
- `GET /actuator/health` and `/actuator/health/readiness` expose health status.

Customer endpoints require a valid Identity-issued customer JWT with `ROLE_CUSTOMER` and the configured customer audience. See [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md) for request fields, formulas, integration configuration, Postman collection, and deployment steps.

## CI

GitHub Actions runs `mvn clean verify` and builds the Docker image for pushes and pull requests.
