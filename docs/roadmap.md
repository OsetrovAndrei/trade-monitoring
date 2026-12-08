# MVP roadmap: waves and streams

The MVP is built by several agent threads in parallel, in four waves: about 4–5 weeks with three streams at a time (about 10 weeks if done one task after another).
Andrew's plan doc (in Russian; link in project memory) is the source of truth. This file is the working copy for agents.
Progress lives in PRs and with the orchestrator, so don't edit this file in a feature PR unless the plan itself changes.

## How streams run
- The orchestrator (the project coordinator) starts the lowest-numbered stream whose dependencies are merged and whose modules no open stream owns. Critical path first: `0.1 → 1.1 → 2.1 → 3.1 → 3.3`.
- At most 3 streams at once. This can go up to 4–5 when the usage limit allows.
- One stream is one thread with one or more small PRs (up to ~500 changed lines each). The thread owns the modules in its row until its last PR merges.
- `architect → X` means the thread first gets a plan from `architect` (Opus) and then `X` (Sonnet) implements it. `test-writer` and `reviewer` run in every stream, and `fixer` (Haiku) handles red CI. Roles and models are in `docs/agents.md`.
- Each wave ends with a gate (see below). The next wave starts once Andrew confirms the gate.

## Rules
1. **Shared things first.** Wave 0 registers every MVP module, every library in `gradle/libs.versions.toml` and contract v1. After that, streams rarely touch `settings.gradle.kts`, the version catalog or `app`. A feature registers its navigation entry from its own module.
2. **One module, one stream.** While a stream is open, only that stream edits the modules in its row. A change anywhere else is a separate small PR, or a request to the owning thread.
3. **Contract first.** An `api-contract` change is its own small PR. It updates the fixtures, adds a `WsProtocolTest`-style test and merges before the code that uses it.
4. **Nobody waits for a neighbour.** The client works on fakes and the JSON fixtures from `api-contract`. The server works on the replay adapter instead of live exchanges.
5. **Pure Kotlin where possible.** The cloud sandbox cannot build Android, so logic lives in JVM modules that the thread can test itself. CI builds and checks Android, and the tablet gets its APK from the CI artifacts.
6. **Wiring is one line.** Registering a module in a `server:service-*` or in `app` is a one-line change. If two open streams touch the same service, merge the earlier PR first and rebase the later one.

## Wave 0: shared foundation (1–2 days, starts when #11 and #12 are merged)
| # | Stream | Owns | Agents | Needs | Done when |
| --- | --- | --- | --- | --- | --- |
| 0.1 | Scaffold | `settings.gradle.kts`, `gradle/libs.versions.toml`, `build-logic`, `app`, `tools:architecture-tests`, `.github/workflows` | architect → android-dev | #11, #12 | Every module in the map below exists, is empty and compiles. Android modules are included only without `-Ptm.skipAndroid=true`, like `app` today. The catalog has Hilt, Navigation 3, Room, DataStore, Retrofit with OkHttp, Vico (for the 1.1 spike), Testcontainers and Flyway. `build-logic` has the Android convention plugins. The Konsist shared-module rule covers only the pure-Kotlin modules, so Android `core:*` modules can use `android.*`. The app shell runs Hilt and Navigation 3 with feature entry points. CI uploads the debug APK as an artifact. |
| 0.2 | API contract v1 + fixtures | `api-contract`, `core:model` | architect → server-dev | #11 | The REST DTOs for candle history, instrument search and news are in place. The WS messages for v1 are frozen. Every message has a JSON fixture that client fakes and server tests both use, and round-trip tests cover them. |
| 0.3 | Aurora tokens | `docs/design` | android-dev | — | The design canvas (variant A, link in project memory) is turned into tokens: colors, type, spacing, radii, glass alpha, and the translucent fallback for API 28–30. |

Module map that 0.1 registers, with the types from the plan doc:
- Pure Kotlin, shared, checked by Konsist: `core:model` and `api-contract` (already exist), `core:common`, `core:domain`.
- Android libraries: `core:designsystem`, `core:ui`, `core:charts`, `core:network`, `core:data`, `core:database`, `core:datastore`, `core:testing`, `feature:chart`, `feature:workspace`, `feature:search`, `feature:watchlist`, `feature:settings`, `feature:news`, `market:moex`. The 1.3 plan may make `core:network` and `core:data` plain JVM so the cloud can test them.
- Server (JVM): `server:history`, `server:instruments`, `server:news`, `server:exchange:replay`, `server:exchange:finnhub`, `server:exchange:kraken`, `server:exchange:moex`. `server:exchange:replay` is the test adapter, not the post-MVP history replay feature.

## Wave 1: building blocks (≈ 1.5 weeks)
| # | Stream | Owns | Agents | Needs | Done when |
| --- | --- | --- | --- | --- | --- |
| 1.1 | Chart engine | `core:charts` | architect → android-dev | 0.1 | A spike compares Vico with an own Canvas renderer: 9 live charts × 500 candles on the tablet, measuring frame time and memory. The result is written down in the PR. The chosen renderer draws candles, line, area and bars, with pan, zoom and a crosshair callback. The scaling code is pure Kotlin with unit tests. |
| 1.2 | Aurora design system | `core:designsystem`, `core:ui` | android-dev | 0.1, 0.3 | The theme is switchable. Glass surfaces use Haze blur on API 31+ and a translucent fill on API 28–30. Base components (bars, cards, chips, buttons, sheets, list rows) have previews. There are no colors outside `core:designsystem`. |
| 1.3 | Client data | `core:network`, `core:data`, `core:database`, `core:datastore`, `core:testing`, `core:common` | architect → android-dev | 0.1, 0.2 | The app keeps one WebSocket with reconnect, backoff and resubscribe, plus a REST client for v1. Repositories expose `Flow`. Candles are cached in Room and settings live in DataStore. Fakes in `core:testing` serve the 0.2 fixtures. `core:common` holds the dispatchers, `Result` and the price and date formatters. |
| 1.4 | Candle history | `server:platform` (DB part), `server:history` | architect → server-dev | 0.2 | **The first PR is the DB plumbing in `server:platform`** (pool, Flyway, a Testcontainers helper), and every other DB user waits for it. After that: closed candles from the bus go into a TimescaleDB hypertable, a paged history endpoint follows contract v1, and gaps are filled from exchange REST. It is hosted in `service-core-api` (schema `core`) unless the architect plan says otherwise. |
| 1.5 | Instrument catalog and search | `server:instruments` | server-dev | 0.2 | The catalog holds Binance and Bybit spot pairs, including xStocks linked to their underlying stock (`AAPLXUSDT` → `AAPL`). It refreshes daily and is tagged with `ContentOrigin`. Search by ticker and name follows contract v1. |
| 1.6 | Replay adapter + end-to-end test | `server:exchange:replay`, CI job | test-writer | 0.1 | `EXCHANGES=replay` plays recorded or generated trades through the normal pipeline. The cloud cannot reach exchanges, so record on Andrew's PC. A CI job starts the services with NATS and checks that a WS client receives ticks and candles. This job is the gate test from then on. |
| 1.7 | Indicators | `core:domain` | test-writer | 0.1 | MA, EMA, RSI and MACD are pure Kotlin and update incrementally on each new candle. Golden-value tests check them against a reference. |

## Wave 2: screens and data sources (≈ 1.5 weeks)
| # | Stream | Owns | Agents | Needs | Done when |
| --- | --- | --- | --- | --- | --- |
| 2.1 | Chart slot | `feature:chart` | android-dev | 1.1, 1.2, 1.3, 1.7 | A slot shows live candles for any symbol and timeframe and scrolls back through history. It switches chart type, shows the 4 indicators and has a full-screen mode. ViewModel tests run on fakes. |
| 2.2 | Grid and workspaces | `feature:workspace` | android-dev | 1.2, 1.3 | Layouts 1, 2, 3, 4, 6, 9, 1+3 and 1+5 work (1–2 slots on a phone). Each slot has an instrument picker. Workspaces are saved locally and restored on start. |
| 2.3 | Search and watchlists | `feature:search`, `feature:watchlist` | android-dev | 1.2, 1.3 | Search works by ticker and name. Watchlists show price and day change. Instruments can be added to a slot from a list. |
| 2.4 | Settings and languages | `feature:settings` | android-dev, fixer | 1.2, 1.3 | RU/EN/UK switches without a restart. The theme is selectable. The Russian-content toggle is off by default and is sent to the server. The server address is configurable. `fixer` fills in the translations. |
| 2.5 | News | `server:news`, `server:service-workers` | architect → server-dev | 1.4 (DB), API keys | Collectors pull from Marketaux, CryptoPanic and RSS. Items are de-duplicated and tagged with tickers and countries. `ContentOrigin.RU` is filtered on the server. Contract v1 serves a REST feed and WS push. |
| 2.6 | US stocks and tokens | `server:exchange:finnhub`, `server:exchange:kraken` | server-dev | 1.5, Finnhub key | Finnhub provides US stock quotes and Kraken provides xStocks, both built with the `add-exchange-adapter` skill. The underlying stock price is available next to each token. |

## Wave 3: finish the MVP (≈ 1 week)
| # | Stream | Owns | Agents | Needs | Done when |
| --- | --- | --- | --- | --- | --- |
| 3.1 | Linked slots | `feature:workspace`, `feature:chart` | android-dev | 2.1, 2.2 | Slots linked by color share symbol and timeframe changes. Crosshair and time stay in sync across slots. |
| 3.2 | News feed | `feature:news` | android-dev | 2.1, 2.5 | The feed can show everything, one slot or one watchlist. It filters by source and language. News markers appear on the chart. |
| 3.3 | Speed on 9 charts, offline cache | wherever measurements point | architect → android-dev | 2.1–2.4 | 9 live charts stay smooth on the tablet, against a target set in the architect plan. Cold start and memory are measured. The last data shows offline. |
| 3.4 | Russian market behind the toggle | `server:exchange:moex`, `market:moex` | server-dev | 1.5 | A MOEX ISS adapter lives in separate modules. It is tagged `ContentOrigin.RU`, off by default, and a build flag can drop it. |
| 3.5 | Deploy | `deploy/`, `docker-compose.yml` | server-dev | VPS | The services run on an EU VPS behind Caddy with HTTPS. The API needs an access token. Postgres is backed up nightly. The steps are in `deploy/README.md`. |

## Gates
| Gate | After | Checks |
| --- | --- | --- |
| 0 | Wave 0 | CI is green and every module compiles. The debug APK from CI installs on the tablet and opens the shell. |
| 1 | Wave 1 | The replay end-to-end test is green in CI. The dev server runs on Andrew's PC (Docker Desktop) and serves candle history. On the tablet, the APK shows the Aurora components (1.2) and the 9-chart spike screen (1.1). |
| 2 | Wave 2 | On the tablet, the app shows live charts in the grid from the dev server. Search, watchlists and settings work. News is available from the API. |
| MVP | Wave 3 | Linked slots, the news feed with chart markers and 9 smooth charts all work. The server runs on the VPS over HTTPS. |

## Blocked on Andrew
- Wave 0 starts once #11 and #12 are merged.
- Gate 1 needs WSL and Docker Desktop finished on his PC for the dev server.
- Wave 2 needs the Finnhub, Marketaux and CryptoPanic API keys. They go in as environment variables or CI secrets, never in code.
- Wave 3 needs an EU VPS (4 vCPU, 8 GB) and a domain.
- He checks the APK on the tablet at each gate.
