-- Collected news. The id is derived from the link, so fetching a feed again changes nothing.
CREATE TABLE news (
    id           TEXT        PRIMARY KEY,
    title        TEXT        NOT NULL,
    summary      TEXT,
    url          TEXT        NOT NULL,
    source       TEXT        NOT NULL,
    language     TEXT        NOT NULL,
    published_at TIMESTAMPTZ NOT NULL,
    symbols      TEXT[]      NOT NULL,
    assets       TEXT[]      NOT NULL, -- base assets and stock codes, what the symbol filter matches
    countries    TEXT[]      NOT NULL,
    origin       TEXT        NOT NULL,
    title_key    TEXT        NOT NULL
);

CREATE INDEX news_published_at ON news (published_at DESC);
CREATE INDEX news_title_key ON news (title_key, published_at);
CREATE INDEX news_assets ON news USING GIN (assets);
