# Replay exchange and the end-to-end check

`EXCHANGES=replay` starts the test exchange (`server:exchange:replay`). It needs no network and plays trades through
the normal pipeline: bus, candle builder, WebSocket gateway. Symbols look like `REPLAY:BTCUSDT`.

| Variable | Meaning | Default |
| --- | --- | --- |
| `REPLAY_SYMBOLS` | comma-separated tickers | `BTCUSDT,ETHUSDT` (or the tickers of the recording) |
| `REPLAY_FILE` | path to a recording, one trade per line: `timeMs,ticker,price,size` (`#` comments allowed); repeats after the last line | generated trades |
| `REPLAY_SEED` | seed of the generated random walk (same seed, same prices) | `42` |
| `REPLAY_INTERVAL_MS` | generated: pause between rounds (one trade per ticker per round) | `250` |
| `REPLAY_STEP_MS` | generated: trade time that passes per round | `1000` |
| `REPLAY_SPEED` | recorded: playback speed, `2` is twice as fast | `1` |

Trade times start at the wall clock when the stream starts, because candles close by wall time.

## End-to-end check
`tools:e2e` subscribes to `REPLAY:BTCUSDT` and waits for ticks and a closed 1m candle.
- In one process (runs with every `build`): `./gradlew -Ptm.skipAndroid=true :tools:e2e:test`.
- Against compose, as CI does (the `e2e` job; it is the gate test for every wave):
  ```bash
  EXCHANGES=replay REPLAY_INTERVAL_MS=20 REPLAY_STEP_MS=10000 docker compose up -d --build market proxy
  ./gradlew -Ptm.skipAndroid=true :tools:e2e:run      # E2E_BASE_URL (default http://localhost:8080), E2E_SYMBOL
  ```
