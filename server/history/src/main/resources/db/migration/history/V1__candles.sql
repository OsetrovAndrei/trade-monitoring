-- Closed candles of every symbol and timeframe, kept in a TimescaleDB hypertable partitioned by open time.
-- The primary key makes recording idempotent: a candle that arrives twice (bus redelivery, backfill overlap) is stored once.
CREATE EXTENSION IF NOT EXISTS timescaledb;

CREATE TABLE candles (
    symbol     TEXT             NOT NULL, -- EXCHANGE:TICKER
    timeframe  TEXT             NOT NULL, -- 1m, 5m, ...
    open_time  TIMESTAMPTZ      NOT NULL,
    open       DOUBLE PRECISION NOT NULL,
    high       DOUBLE PRECISION NOT NULL,
    low        DOUBLE PRECISION NOT NULL,
    close      DOUBLE PRECISION NOT NULL,
    volume     DOUBLE PRECISION NOT NULL,
    PRIMARY KEY (symbol, timeframe, open_time)
);

SELECT create_hypertable('candles', 'open_time', chunk_time_interval => INTERVAL '30 days');
