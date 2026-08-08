CREATE TABLE invoices
(
    id                            UUID PRIMARY KEY,
    subscription_id               UUID           NOT NULL REFERENCES subscriptions (id),
    user_id                        BIGINT         NOT NULL,
    issued_at                      DATE           NOT NULL,
    amount                         NUMERIC(10, 2) NOT NULL,
    subscription_type              VARCHAR(20)    NOT NULL,
    subscription_activation_date   DATE           NOT NULL,
    created_at                     TIMESTAMPTZ    NOT NULL DEFAULT now(),

    -- Страховка от повторного выставления счёта за одну и ту же дату при повторном
    -- запуске биллинга (например, после сбоя посреди обработки батча).
    CONSTRAINT ux_invoices_subscription_issued_at UNIQUE (subscription_id, issued_at)
);

CREATE INDEX ix_invoices_user ON invoices (user_id);
