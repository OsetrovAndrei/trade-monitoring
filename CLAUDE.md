# TradeMonitoring: rules for Claude

Personal app (maybe a store release later): charts for crypto and tokenized stocks + a financial news feed.
Native Android (Kotlin, Jetpack Compose, minSdk 28) and a Ktor server. iOS comes later as a separate Swift port.
The owner (Andrew) writes in Russian: chat replies and user-facing docs are in Russian. Code, comments, commits, PR titles and descriptions are in English.

## Read first
- `README.md`: module map and the four architectural rules.
- `docs/agents.md`: who does what (agents, models, skills, parallel work). Check it before splitting work.
- `docs/roadmap.md`: MVP waves and streams. Find your stream's row first: the modules you own, what you depend on and when you are done.
- Exchange/environment quirks: project memory note `server-market-exchanges`.

## Commands
```bash
./gradlew -Ptm.skipAndroid=true build          # server + shared modules + Konsist tests (no Android SDK)
./gradlew -Ptm.skipAndroid=true :server:service-market:test   # one module, prefer this while iterating
./gradlew assembleDebug testDebugUnitTest      # Android: APK + unit tests (needs Google Maven + SDK; in the cloud CI does this)
docker compose up --build                      # full environment
```
- Cloud sandbox: no access to Binance/Bybit or dl.google.com; Maven Central sometimes answers 429 (wait 60s, retry). `-Ptm.skipAndroid=true` never resolves AGP or Google Maven (it uses `build.server.gradle.kts` as the root script, so keep its Kotlin plugin lines in sync with `build.gradle.kts`), so the cloud builds the server and pure-Kotlin modules as they are. Android code can only be checked by CI: read the Android job's result and its APK artifact.
- Build flags: `-Ptm.skipAndroid=true` (no Android modules), `-Ptm.excludeRu=true` (drops `market:moex` and `server:exchange:moex`), `-Ptm.jdk=NN` (toolchain JDK for both server and Android modules).
- Andrew's Windows PC has JDK 27 only: pass `-Ptm.jdk=27` (the `tm.kotlin-jvm` toolchain defaults to 21). In PowerShell, quote Gradle args: `"-Ptm.skipAndroid=true"`.
- When something fails, re-run only the failing module/test, not the whole build.

## Architecture (do not break)
- Multi-module is mandatory: shared `core:*`, reusable `feature:*`, separable `market:*` (e.g. `market:moex`), `api-contract`, `server:*`. New code goes into the right module, never into `app` just because it is handy.
- Client: MVVM/UDF, immutable `UiState`, one-way events, Navigation 3. A domain/use-case layer only where logic is reused. Not classic MVVM+Clean.
- Shared pure-Kotlin modules (`core:model`, `core:common`, `core:domain`, `api-contract`): no `android.*`, no Ktor, no `server.*`. Konsist enforces it (`tools:architecture-tests`). The other `core:*` modules (design system, charts, data, database) are Android libraries; see the module map in `docs/roadmap.md`.
- Server services talk only via `EventBus` events and `api-contract` HTTP; each owns its PostgreSQL schema; only `server:platform` touches NATS.
- Client stays thin: logic lives on the server, the contract is the OpenAPI/WS in `api-contract`.
- Everything Russia-related (MOEX, RUB pairs, RU media, RU issuers' news) is tagged `ContentOrigin.RU`, hidden by default, filtered server-side, and lives in separable modules.
- UI language default is Russian, switchable RU/EN/UK; all user-visible strings in resources, never hardcoded. Russian UI language is not the Russian-content toggle.
- Design: "Aurora" (liquid glass, dark). API 28-30 have no real blur: use the translucent fill fallback. Themes must stay switchable, so no hardcoded colors outside the design-system module.
- Secrets only through environment variables. No financial advice features: the AI assistant is informational with a disclaimer and never trades.

## Workflow
- Small PRs, one concern each, CI green before asking for review. Plan first for anything touching more than ~3 files or a module boundary.
- Merging (Andrew, 2026-12-08): a simple PR (tests, docs, translations, dependency bumps) is merged by its own thread once CI is green and `reviewer` found nothing blocking. Anything else waits for Andrew.
- Commits: author `Andrew Osetrov <AndruxaOsetrov@gmail.com>` (set via local git config), Claude as `Co-Authored-By` trailer.
- PR title and body in English; follow `.github/pull_request_template.md`.
- Add or update tests with the code. Contract changes (`api-contract`) need a test in `WsProtocolTest` style.
- Do not add dependencies without adding them to `gradle/libs.versions.toml`.
- Keep threads short: one stream per thread. The thread lives until its stream's last PR is merged (it waits for CI and merges simple PRs itself), writes non-obvious facts to project memory, and the next stream gets a new thread.
