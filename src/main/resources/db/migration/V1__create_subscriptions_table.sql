CREATE TABLE subscriptions
(
    id                 UUID PRIMARY KEY,
    user_id            BIGINT      NOT NULL,
    type               VARCHAR(20) NOT NULL,
    status             VARCHAR(20) NOT NULL,
    activation_date    DATE        NOT NULL,
    billing_day        INTEGER     NOT NULL,
    next_invoice_date  DATE        NOT NULL,
    cancelled_at       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Инвариант "не больше одной активной подписки на пользователя" защищён на уровне БД,
-- а не только проверкой в сервисе: только так он гарантирован при гонке параллельных запросов.
CREATE UNIQUE INDEX ux_subscriptions_active_user ON subscriptions (user_id) WHERE status = 'ACTIVE';

-- Выборка подписок, по которым планировщику пора выставить счёт.
CREATE INDEX ix_subscriptions_due ON subscriptions (next_invoice_date) WHERE status = 'ACTIVE';

CREATE INDEX ix_subscriptions_user ON subscriptions (user_id);
