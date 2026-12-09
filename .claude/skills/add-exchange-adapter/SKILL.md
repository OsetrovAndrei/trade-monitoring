---
name: add-exchange-adapter
description: Add a new exchange or market-data source (crypto, tokenized stocks, later MOEX) to the market service. Use when asked to connect Binance-like venues or new tickers.
---
1. Templates: `server/exchange/binance`, `server/exchange/bybit`. `server:exchange:core` holds `ExchangeAdapter` and the reconnecting WS stream.
2. Stream 0.1 pre-registers the MVP adapters (`docs/roadmap.md`). Only if the module doesn't exist yet: create `server/exchange/<name>` with its own `build.gradle.kts` (convention plugin `tm.kotlin-jvm`), add `include(":server:exchange:<name>")` to `settings.gradle.kts`, and add `<name>` to the `exchanges` list in `ModuleBoundariesTest` (`tools/architecture-tests`) so the adapter-isolation rule covers it.
3. Implement `ExchangeAdapter`: `trades(tickers)` returns a `Flow<Tick>` (`api-contract`); subscribe in batches and ping/keepalive as the venue requires. The adapter never touches the bus: `service-market` publishes the ticks to `md.<exchange>.<TICKER>.trade` (`startIngestion` in `TickIngestor.kt`) and builds the candles (`CandleAggregator`). If the venue has a REST klines endpoint, also implement the optional `candles(...)` for history backfill (added by stream 0.4).
4. Register the adapter with one line in `service-market`'s registration list (stream 0.4; before 0.4 is merged, follow `createFeeds` in `MarketService.kt`). Env config: `<NAME>_SYMBOLS`, `<NAME>_WS_URL`, and add the name to `EXCHANGES` (empty `EXCHANGES` means off).
5. Russian venues (MOEX and similar): tag everything `ContentOrigin.RU`, put in a separable module, off by default.
6. Tests with recorded sample messages (no network): parsing, reconnect, subscription batching. Once registered, its status shows up in `GET /status/exchanges`.
7. The cloud sandbox cannot reach the venue: say the live smoke test must be run on Andrew's PC.
