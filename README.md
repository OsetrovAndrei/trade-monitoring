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
| `core:common` | Pure Kotlin: dispatchers, `Result`, price and date formatters (filled by stream 1.3) |
| `core:domain` | Pure Kotlin: use cases and indicators (MA, EMA, RSI, MACD) |
| `core:navigation` | Navigation 3 keys of every MVP screen and the app-shell binding points (navigation entries, debug demos, start destination, theme) |
| `core:designsystem` | Aurora theme, tokens and base components |
| `core:ui` | Cross-feature contracts: `SlotContent`, `InstrumentPicker`, `ChartOverlay` |
| `core:charts` | Chart engine |
| `core:network` | WebSocket and REST client |
| `core:data` | Repositories (`Flow`), the only source of data for features |
| `core:database` | Room cache |
| `core:datastore` | Settings in DataStore |
| `core:testing` | Test-only: fakes and fixtures |
| `feature:chart`, `feature:workspace`, `feature:search`, `feature:watchlist`, `feature:settings`, `feature:news` | Reusable features; never depend on each other |
| `market:moex` | Russian market (`ContentOrigin.RU`), separable: `-Ptm.excludeRu=true` drops it |
| `server:history` | Candle history, hosted by `service-core-api` |
| `server:instruments` | Instrument catalog and search, hosted by `service-market` |
| `server:news` | News collectors, hosted by `service-workers` |
| `server:exchange:*` | `core` (adapter API), `binance`, `bybit`, `replay` (test adapter), `finnhub`, `kraken`, `moex` (RU, dropped by `-Ptm.excludeRu=true`); hosted by `service-market` |
| `tools:architecture-tests` | Konsist boundary tests: services don't import each other, only the platform knows about NATS, pure shared modules stay free of Android and Ktor, adapters and hosted modules are isolated, features never import each other |
| `app` | Android app shell (minSdk 28, Android 9): Hilt, Navigation 3, per-app languages (ru, en, uk), debug menu. Depends on every Android module it ships |
| `build-logic` | Gradle convention plugins `tm.kotlin-jvm` and `tm.ktor-service` |
| `build-logic-android` | Android convention plugins `tm.android-application`, `tm.android-library`, `tm.android-feature`, `tm.android-hilt`; included only when Android is built |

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

Build flags: `-Ptm.skipAndroid=true` builds without the Android modules and never touches Google Maven; `-Ptm.excludeRu=true` drops the Russia-related modules (`market:moex`, `server:exchange:moex`); `-Ptm.jdk=NN` picks the toolchain JDK (default 21).

Without `NATS_URL` a service starts with an in-memory bus, which is handy for running a single service from the IDE.

## Rules

1. Services communicate only through `EventBus` events and the HTTP APIs in `api-contract`, never by importing each other's code.
2. Each service owns its PostgreSQL schema (`market`, `core`, `assistant`, `workers`); never read another service's tables.
3. Everything Russia-related is tagged `ContentOrigin.RU` and hidden by default.
4. Secrets only via environment variables.
