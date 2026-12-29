# MVP roadmap: waves and streams

The MVP is built by several agent threads in parallel, in four waves: about 4–5 weeks with three streams at a time (about 10 weeks if done one task after another).
Andrew's plan doc (in Russian; link in project memory) is the source of truth. This file is the working copy for agents.
Progress lives in PRs and with the orchestrator, so don't edit this file in a feature PR unless the plan itself changes.

## How streams run
- The orchestrator (the project coordinator) starts the lowest-numbered stream whose dependencies are merged and whose modules no open stream owns. Critical path first: `0.1 → 1.1 → 2.1 → 3.1 → 3.3`.
- At most 3 streams at once. This can go up to 4–5 when the usage limit allows.
- One stream is one thread with one or more small PRs (up to ~500 changed lines each). The thread owns the modules in its row and lives until its last PR merges: it waits for CI, merges simple PRs itself and hands the rest to Andrew (`CLAUDE.md`, Workflow).
- `architect → X` means the thread first gets a plan from `architect` (Opus) and then `X` (Sonnet) implements it. `test-writer` and `reviewer` run in every stream, and `fixer` (Haiku) handles red CI. Roles and models are in `docs/agents.md`.
- Each wave ends with a gate (see below). The next wave starts once Andrew confirms the gate.

## Rules
1. **Shared things first.** Wave 0 registers every MVP module, every library in `gradle/libs.versions.toml`, contract v1 and the wiring points. After that, streams rarely touch `settings.gradle.kts`, the version catalog, `app` or a service's startup code.
2. **One module, one stream.** While a stream is open, only that stream edits the modules in its row. A change anywhere else is a separate small PR, or a request to the owning thread.
3. **Contract first.** An `api-contract` change is its own small PR. It updates the fixtures, adds a `WsProtocolTest`-style test and merges before the code that uses it.
4. **Nobody waits for a neighbour.** The client works on fakes and the JSON fixtures from `api-contract`. The server works on the replay adapter instead of live exchanges. Features never depend on each other: they meet through the contracts in `core:ui` (1.2) and the repositories in `core:data` (1.3).
5. **Pure Kotlin where possible.** The cloud sandbox cannot build Android, so a thread can test logic itself only in pure-Kotlin modules (`core:domain`, `core:common`, server modules), and it puts logic there when its row owns them. Logic that stays in an Android module (like the chart scaling in `core:charts`) is unit-tested in CI. The tablet gets its APK from the CI artifacts.
6. **Wiring needs no shared edits.** `app` already depends on every module it ships (0.1). A feature adds its navigation entries, demo screens and contract implementations through Hilt from its own module, never by editing `app`. Every binding point is declared so the Hilt graph compiles before anything is bound: `@Multibinds` for sets, `@BindsOptionalOf` for single implementations, and the consumer handles the empty case. On the server, adapters, catalog sources and hosted modules are discovered at startup from their own modules (after 0.4), so the service's code does not change. If two open streams still have to touch the same file, merge the earlier PR first and rebase the later one.

## Module map (registered by 0.1)
- Pure Kotlin, shared, checked by Konsist: `core:model` and `api-contract` (already exist), `core:common`, `core:domain`.
- Android libraries: `core:navigation` (navigation keys and the app-shell binding points), `core:designsystem`, `core:ui`, `core:charts`, `core:network`, `core:data`, `core:database`, `core:datastore`, `core:testing`, `feature:chart`, `feature:workspace`, `feature:search`, `feature:watchlist`, `feature:settings`, `feature:news`, `market:moex`.
- Server (JVM), with host service: `server:history` (core-api), `server:instruments` (market), `server:news` (workers), `server:exchange:replay`, `server:exchange:finnhub`, `server:exchange:kraken`, `server:exchange:moex` (all market). `server:exchange:replay` is the test adapter, not the post-MVP history replay feature.

## Wave 0: shared foundation (1–2 days)
| # | Stream | Owns | Agents | Needs |
| --- | --- | --- | --- | --- |
| 0.1 | Scaffold | `settings.gradle.kts`, the root `build.gradle.kts`, `gradle/libs.versions.toml`, `build-logic`, `app`, `core:navigation`, `tools:architecture-tests`, `.github/workflows` | architect → android-dev | — |
| 0.2 | Contract v1 and one entry point | `api-contract`, `core:model`, `docker-compose.yml` | architect → server-dev | — |
| 0.3 | Aurora tokens | `docs/design` | android-dev | — |
| 0.4 | Market wiring | `server:service-market`, `server:exchange:core`, `server:exchange:binance` and `server:exchange:bybit` (registration and settings only), `server:platform` (bus subjects) | architect → server-dev | — |

Done when:
- **0.1** Every module in the map exists, is empty, compiles and is listed in the `README.md` module table. Android modules are included only without `-Ptm.skipAndroid=true`, like `app` today, and a build flag drops the RU modules (`market:moex`, `server:exchange:moex`). The Android convention plugins live apart from `tm.kotlin-jvm` and read `tm.jdk` too. A `-Ptm.skipAndroid=true` build never resolves AGP or Google Maven, so the cloud builds the server without the skip-worktree trick in `CLAUDE.md`. 0.1 removes that note, and it must not use the trick itself, because it edits the root `build.gradle.kts`. The catalog has Hilt (with its Gradle plugin and KSP), Navigation 3 with its Hilt and lifecycle ViewModel integrations, Room, DataStore, Retrofit with OkHttp and the kotlinx-serialization converter, AppCompat (per-app languages below API 33), Haze, Vico (for the 1.1 spike), Turbine, Testcontainers and Flyway. `app` depends on every Android module except the test-only `core:testing` (and on `market:moex` unless the RU flag drops it), so no MVP feature edits it. `core:navigation` holds the navigation key of every MVP screen and the app-shell binding points: navigation entries and debug-menu demos (sets), the start destination, the theme wrapper and the selected theme (optional, with defaults). The app shell runs Hilt and Navigation 3, opens the debug menu until a start destination is bound, and supports per-app languages (ru, en, uk). Konsist: the shared-module rule covers only the pure-Kotlin modules, the adapter-isolation rule covers every `server:exchange:*` module without a hardcoded list, and a new rule lets a hosted server module be imported only by its host service. CI runs `assembleDebug` and `testDebugUnitTest` for the Android modules and uploads the debug APK as an artifact.
- **0.2** The REST DTOs for candle history, instrument search and the news feed, and the WS messages for v1, are frozen. Every message has a JSON fixture that client fakes and server tests both use, with round-trip tests. Requests that return instruments or news carry `showRussianContent` (default false), and the server filters with `ContentPreferences.allows`. The contract gives each service a path prefix under one base URL, and `docker-compose.yml` gets a dev reverse proxy (Caddy) that routes them and strips the prefix, so the app needs one address and no service changes its routes. News has no WS push in the MVP: the app refreshes the REST feed. 0.2 also rewords the `ContentPolicy` KDoc in `core:model` to `ContentPreferences.allows`, and makes an empty `EXCHANGES` in `docker-compose.yml` turn exchanges off (`${EXCHANGES-…}` instead of `${EXCHANGES:-…}`). It also passes `BINANCE_SYMBOLS` and `BYBIT_SYMBOLS` to the container only when they are set, so a plain `docker compose up` streams the default tickers. Today `${…:-}` passes an empty string, which `MarketConfig` reads as no tickers, so nothing streams.
- **0.3** The design canvas (variant A, link in project memory) is turned into tokens: colors, type, spacing, radii, glass alpha, and the translucent fallback for API 28–30.
- **0.4** Adapters, catalog sources (an `InstrumentSource` next to `ExchangeAdapter` in `server:exchange:core`) and hosted modules are discovered at startup from their own modules, for example with `ServiceLoader`. `service-market` depends on whichever `server:exchange:*` projects the build includes, so a new adapter needs no edit in the service. Once 0.1's RU flag lands, it drops MOEX with no code change (0.4 does not add the flag). Binance and Bybit register the same way and read their `BINANCE_*` and `BYBIT_*` settings in their own modules instead of `MarketConfig`. An unknown name in `EXCHANGES` fails at startup instead of being dropped. `ExchangeAdapter` gets an optional REST `candles(...)` for backfill (default: not supported), and market answers backfill requests from the bus with closed candles. The request and reply events live in `server:platform`, not `api-contract`. 0.4 also rewords the `ContentPolicy` KDoc in `RealtimeGateway.kt` to `ContentPreferences.allows`.

## Wave 1: building blocks (≈ 1.5 weeks)
| # | Stream | Owns | Agents | Needs |
| --- | --- | --- | --- | --- |
| 1.1 | Chart engine | `core:charts` | architect → android-dev | 0.1 |
| 1.2 | Design system and cross-feature contracts | `core:designsystem`, `core:ui` | android-dev | 0.1, 0.3 |
| 1.3 | Client data | `core:network`, `core:data`, `core:database`, `core:datastore`, `core:testing`, `core:common` | architect → android-dev | 0.1, 0.2 |
| 1.4 | Candle history | `server:platform` (DB part), `server:history`, `server:service-core-api`, `server:exchange:binance`, `server:exchange:bybit` | architect → server-dev | 0.1, 0.2, 0.4 |
| 1.5 | Instrument catalog and search | `server:instruments` | server-dev | 0.1, 0.2, 0.4 |
| 1.6 | Replay adapter + end-to-end test | `server:exchange:replay`, the CI e2e job | server-dev, test-writer | 0.1, 0.2, 0.4 |
| 1.7 | Indicators | `core:domain` | android-dev, test-writer | 0.1 |

Done when:
- **1.1** A spike compares Vico with an own Canvas renderer: 9 live charts × 500 candles on the tablet, measuring frame time and memory, with the result written down in the PR. The chosen renderer draws candles, line, area, bars and news markers, with pan, zoom and a crosshair callback. It also takes an external crosshair position and visible range, which 3.1 uses to sync slots. Colors and formatters come in as parameters, so 1.1 waits for neither 1.2 nor 1.3. The scaling code stays in `core:charts`, with unit tests that run in CI. A 9-chart demo screen sits in the debug menu.
- **1.2** The theme is switchable. Glass surfaces show the saturated background on API 31+ and a translucent fill on API 28–30. Base components (bars, cards, chips, buttons, sheets, list rows) have previews and a demo screen in the debug menu. There are no colors outside `core:designsystem`. `core:ui` also defines the cross-feature contracts that features implement and bind with Hilt: `SlotContent` (what a grid slot shows), `InstrumentPicker` and `ChartOverlay` (markers drawn on a chart). They are declared so the graph compiles with no implementation (`@BindsOptionalOf` for `SlotContent` and `InstrumentPicker`, `@Multibinds` for `ChartOverlay`), and the Aurora theme is bound as the 0.1 theme wrapper.
- **1.3** The app keeps one WebSocket with reconnect, backoff and resubscribe, plus a REST client for v1 through the one base URL. Both read the server address and the access token from the settings store, and the REST client also sends `showRussianContent` from it (WS v1 has no such field). Repositories expose `Flow`: `WorkspaceRepository` (workspaces, slots with their link group, and the active slot), `WatchlistRepository`, and the settings store (theme, `showRussianContent`, server address, access token), which also binds the selected theme for 0.1. Candles, workspaces and watchlists are cached in Room, settings live in DataStore, and fakes in `core:testing` serve the 0.2 fixtures. `core:common` holds the dispatchers, `Result` and the price and date formatters.
- **1.4** **The first PR is the DB plumbing in `server:platform`** (pool, Flyway, a Testcontainers helper), and every other DB user waits for it. After that, closed candles from the bus go into a TimescaleDB hypertable in `server:history`, which 1.4 wires into `service-core-api` (schema `core`), with a paged history endpoint per contract v1. Missing ranges are requested from market over the bus, and Binance and Bybit implement the 0.4 `candles(...)` for that. Each hosted module keeps its own migrations, and the integration tests use Testcontainers in CI.
- **1.5** The catalog holds Binance and Bybit spot pairs, including xStocks linked to their underlying stock (`AAPLXUSDT` → `AAPL`). It is hosted in `service-market`, kept in memory and refreshed daily from the venues' public instrument lists (no DB in the MVP). The Binance and Bybit catalog sources live in `server:instruments` itself, so the adapters (owned by 1.4) stay untouched. Later venues add a catalog source from their own module through the 0.4 `InstrumentSource`. Every instrument has a `ContentOrigin`, and RU ones are hidden unless `showRussianContent` is set. Search by ticker and name follows contract v1.
- **1.6** `EXCHANGES=replay` plays recorded or generated trades through the normal pipeline. The cloud cannot reach exchanges, so record on Andrew's PC. A CI job starts the services with NATS and the dev proxy and checks that a WS client receives ticks and candles. This job is the gate test from then on.
- **1.7** MA, EMA, RSI and MACD are pure Kotlin and update incrementally on each new candle. `test-writer` adds golden-value tests against a reference.

## Wave 2: screens and data sources (≈ 1.5 weeks)
| # | Stream | Owns | Agents | Needs |
| --- | --- | --- | --- | --- |
| 2.1 | Chart slot | `feature:chart` | android-dev | 1.1, 1.2, 1.3, 1.7 |
| 2.2 | Grid and workspaces | `feature:workspace` | android-dev | 1.2, 1.3 |
| 2.3 | Search and watchlists | `feature:search`, `feature:watchlist` | android-dev | 1.2, 1.3 |
| 2.4 | Settings and languages | `feature:settings` | android-dev, fixer | 1.2, 1.3 |
| 2.5 | News | `server:news`, `server:service-workers` | architect → server-dev | 1.4 (DB), API keys |
| 2.6 | US stocks and tokens | `server:exchange:finnhub`, `server:exchange:kraken`, `server:instruments` | server-dev | 1.5, Finnhub key |

Done when:
- **2.1** The slot implements `SlotContent`: live candles for any symbol and timeframe, scroll-back through history, chart type switch, the 4 indicators and a full-screen mode. It draws the markers of any bound `ChartOverlay`. ViewModel tests run on fakes.
- **2.2** Layouts 1, 2, 3, 4, 6, 9, 1+3 and 1+5 work (1–2 slots on a phone). Each slot shows `SlotContent` and swaps its instrument through `InstrumentPicker`. Workspaces are saved through `WorkspaceRepository` and restored on start, and 2.2 binds the grid as the start destination.
- **2.3** Search works by ticker and name, shows an xStock's underlying stock and implements `InstrumentPicker`. Watchlists (`WatchlistRepository`) show price and day change. "Add to slot" writes the active slot through `WorkspaceRepository`.
- **2.4** RU/EN/UK switches without restarting the app, through the per-app languages from 0.1. The theme is selectable. The Russian-content toggle is off by default and is saved as `showRussianContent` in the settings store, which the REST client sends. The server address and the access token are configurable. `fixer` fills in the `feature:settings` translations.
- **2.5** Collectors pull from Marketaux, CryptoPanic and RSS. Items are de-duplicated and tagged with tickers and countries. `ContentOrigin.RU` is filtered on the server. The REST feed follows contract v1.
- **2.6** Finnhub provides US stock quotes and Kraken provides xStocks, both built with the `add-exchange-adapter` skill. Each registers its adapter and catalog source from its own module. The catalog links each token to its underlying stock, so the app can open both.

## Wave 3: finish the MVP (≈ 1 week)
| # | Stream | Owns | Agents | Needs |
| --- | --- | --- | --- | --- |
| 3.1 | Linked slots | `feature:workspace`, `feature:chart` | android-dev | 2.1, 2.2 |
| 3.2 | News feed | `feature:news` | android-dev | 2.1, 2.5 |
| 3.3 | Speed on 9 charts, offline cache | `app`, `core:*`, `feature:*` (no other stream owns them by then) | architect → android-dev | 3.1, 3.2 |
| 3.4 | Russian market behind the toggle | `server:exchange:moex`, `market:moex` | server-dev, android-dev | 1.5 |
| 3.5 | Deploy | `deploy/`, `docker-compose.yml` | server-dev | VPS |

Done when:
- **3.1** Slots in the same link group (a color, stored by `WorkspaceRepository`) share symbol and timeframe changes. Crosshair and time stay in sync across them through the external crosshair and visible range of `core:charts`.
- **3.2** The feed can show everything, the active slot (from `WorkspaceRepository`) or one watchlist (from `WatchlistRepository`), and filters by source and language. News markers appear on the chart through a `ChartOverlay` binding, with no edits in `feature:chart`.
- **3.3** 9 live charts stay smooth on the tablet, against a target set in the architect plan. Cold start and memory are measured. The last data shows offline.
- **3.4** A MOEX ISS adapter and catalog source live in separate modules. They are tagged `ContentOrigin.RU` and off by default, they register themselves from their own module, and the 0.1 build flag drops them with no code change.
- **3.5** The services run on an EU VPS behind Caddy with HTTPS, reusing the 0.2 routes. The API needs an access token, which the app sends (2.4, 1.3). Postgres is backed up nightly. The steps are in `deploy/README.md`.

## Gates
| Gate | After | Checks |
| --- | --- | --- |
| 0 | Wave 0 | CI is green and every module compiles. The debug APK from CI installs on the tablet and opens the shell with its debug menu. |
| 1 | Wave 1 | The replay end-to-end test is green in CI. The dev server runs on Andrew's PC (Docker Desktop) and serves candle history through the dev proxy. On the tablet, the debug menu shows the Aurora components (1.2) and the 9-chart spike (1.1). |
| 2 | Wave 2 | On the tablet, the app shows live charts in the grid from the dev server. Search, watchlists and settings work. News is available from the API. |
| MVP | Wave 3 | Linked slots, the news feed with chart markers and 9 smooth charts all work. The server runs on the VPS over HTTPS. |

## Blocked on Andrew
- Gate 1 needs WSL and Docker Desktop finished on his PC for the dev server.
- Wave 2 needs the Finnhub, Marketaux and CryptoPanic API keys. They go in as environment variables or CI secrets, never in code.
- Wave 3 needs an EU VPS (4 vCPU, 8 GB) and a domain.
- He checks the APK on the tablet at each gate.
