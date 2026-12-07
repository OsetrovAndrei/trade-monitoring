# TradeMonitoring

An app with charts for crypto and tokenized stocks (later US stocks and, optionally, MOEX) plus a financial news feed. Native Android client in Kotlin and Jetpack Compose; server in Kotlin and Ktor.

## Structure

| Module | Contents |
| --- | --- |
| `core:model` | Shared models with no `android.*` or Ktor: `Symbol` (`EXCHANGE:TICKER`), timeframes, content origin tags |
| `api-contract` | REST DTOs and the WebSocket protocol, shared by client and server |
| `server:platform` | `EventBus` (NATS or in-memory), environment config, `/health`, JSON, logging |
| `server:service-market` | Exchanges, candles, analytics, WebSocket gateway `/ws/v1/market` |
| `server:service-core-api` | Sign-in, workspaces, portfolio, alert rules, history |
| `server:service-assistant` | AI assistant on Claude |
| `server:service-workers` | News, alert evaluation, notifications |
| `tools:architecture-tests` | Konsist boundary tests: services don't import each other, only the platform knows about NATS, shared modules stay free of Android and Ktor |
| `app` | Android app (minSdk 28, Android 9) |
| `build-logic` | Gradle convention plugins `tm.kotlin-jvm` and `tm.ktor-service` |

## Running

```bash
# Server: build and tests (no Android SDK needed)
./gradlew -Ptm.skipAndroid=true build

# Full environment: 4 services, NATS JetStream, PostgreSQL + TimescaleDB, Redis
docker compose up --build
curl localhost:8081/health

# Android
./gradlew :app:installDebug
```

Without `NATS_URL` a service starts with an in-memory bus, which is handy for running a single service from the IDE.

## Rules

1. Services communicate only through `EventBus` events and the HTTP APIs in `api-contract`, never by importing each other's code.
2. Each service owns its PostgreSQL schema (`market`, `core`, `assistant`, `workers`); never read another service's tables.
3. Everything Russia-related is tagged `ContentOrigin.RU` and hidden by default.
4. Secrets only via environment variables.
