# FixForward Lifecycle Service Developer Guide

## Purpose

This service evaluates deterministic product lifecycle options. It creates an assessment, calculates feasibility and scores, ranks options, and returns explanations. Product Service, Quotation Service and AI explanation calls remain integration boundaries until their contracts are available.

## Build and test

Run `cd C:\Users\tammu\.codex\.chatgpt-projects\g-p-6af9d1d7b5388191a4912c6c7320959c\fixforward-lifecycle-service`, then `java -version`, `mvn -version`, `mvn -B clean verify` and `git diff --check`. The build uses Java 21 and runs `LifecycleOptionTests`.

## Docker

Run `mvn -B clean package -DskipTests`, `docker compose up --build --detach`, `docker compose ps` and `Invoke-RestMethod http://localhost:8087/actuator/health`. The API listens on host port 8087. PostgreSQL listens on host port 55437. Flyway creates lifecycle_assessments and lifecycle_options.

## API workflow

Create with `POST /api/v1/lifecycle-assessments` using productId, customerId, optional repairRequestId, conditionScore from 0 to 100 and ageYears greater than or equal to 0. Read with `GET /api/v1/lifecycle-assessments/{id}`. The response contains ranked repair, replacement, sell, exchange, refurbish, resale, recycle and parts recovery options.

## Postman clicks

Open Postman, click Collections, import the Lifecycle collection, choose the local environment with `baseUrl=http://localhost:8087`, click Runner, select all requests and click Start run. Run health, create assessment and retrieve assessment in that order. Reuse the id returned by create.

## Rules

Repair is feasible at condition 35 or higher. Replacement becomes more attractive as age increases. Sell, exchange, refurbish, resale and parts recovery use condition thresholds. Recycling is always feasible. Scores and estimated values are deterministic, then returned highest score first.

## CI and pull request

GitHub Actions runs `mvn -B verify` on pushes and pull requests. Use `git checkout -b feature/k6-lifecycle-service`, `git add .`, `git commit -m "Implement K6 lifecycle service"`, `git push -u origin feature/k6-lifecycle-service` and `gh pr create --base main --title "Implement K6 Lifecycle Service"`.

## Troubleshooting

Use `docker compose logs -f lifecycle-service`, `docker compose logs -f lifecycle-postgres`, `docker compose down` and `netstat -ano | findstr :8087`. A 400 means validation failed. A 404 means an assessment id is unknown. Add a new Flyway migration instead of editing an applied migration.
