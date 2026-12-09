---
name: add-exchange-adapter
description: Add a new exchange or market-data source (crypto, tokenized stocks, later MOEX) to the market service. Use when asked to connect Binance-like venues or new tickers.
---
1. NOTE: `server:exchange:*`, `ExchangeAdapter`, the `EXCHANGES`/`<NAME>_SYMBOLS`/`<NAME>_WS_URL` env vars and `GET /status/exchanges` arrive with the live-exchanges PR (#11). If they are not on main yet, wait for it or read `server:service-market` and ask. Templates: `server/exchange/binance`, `server/exchange/bybit`; `server:exchange:core` holds `ExchangeAdapter` and the reconnecting WS stream.
2. Create `server/exchange/<name>` with its own `build.gradle.kts` (convention plugin `tm.kotlin-jvm`), add `include(":server:exchange:<name>")` to `settings.gradle.kts`, and add `<name>` to the `exchanges` list in `ModuleBoundariesTest` (`tools/architecture-tests`) so the adapter-isolation rule covers it.
3. Implement `ExchangeAdapter`: subscribe in batches, ping/keepalive as the venue requires, parse trades and candles (1m to 1d) into `api-contract` types, publish to bus subject `md.<exchange>.<TICKER>.trade`.
4. Env config: `<NAME>_SYMBOLS`, `<NAME>_WS_URL`, add the name to `EXCHANGES`. Empty means off.
5. Russian venues (MOEX and similar): tag everything `ContentOrigin.RU`, put in a separable module, off by default.
6. Tests with recorded sample messages (no network): parsing, reconnect, subscription batching. Expose status in `GET /status/exchanges`.
7. The cloud sandbox cannot reach the venue: say the live smoke test must be run on Andrew's PC.
