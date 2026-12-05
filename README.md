# FixForward Lifecycle Service

Lifecycle decision service for repair, replacement, selling, exchange, refurbishment, resale, recycling and parts recovery options.

```powershell
mvn -B clean verify
docker compose up --build --detach
Invoke-RestMethod http://localhost:8087/actuator/health
```

See `docs/DEVELOPER_GUIDE.md` for the complete K6 workflow.
