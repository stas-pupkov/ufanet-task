CREATE TABLE outbox_messages
(
    id              UUID PRIMARY KEY,
    aggregate_type  VARCHAR(30)  NOT NULL,
    aggregate_id    UUID         NOT NULL,
    event_type      VARCHAR(50)  NOT NULL,
    payload         JSONB        NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at    TIMESTAMPTZ,
    attempts        INT          NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_error      VARCHAR(2000)
);

-- Выборка неотправленных сообщений для релея; частичный индекс держит его компактным,
-- так как опубликованные записи со временем удаляются задачей очистки.
CREATE INDEX ix_outbox_pending_dispatch ON outbox_messages (next_attempt_at) WHERE published_at IS NULL;

CREATE INDEX ix_outbox_published_at ON outbox_messages (published_at) WHERE published_at IS NOT NULL;
