CREATE TABLE outbox (
                        id             bigserial PRIMARY KEY,
                        delivery_id    uuid NOT NULL REFERENCES deliveries (id),
                        channel        varchar(16) NOT NULL,
                        priority_rank  smallint NOT NULL,
                        kind           varchar(16) NOT NULL,
                        available_at   timestamptz NOT NULL,
                        published_at   timestamptz,
                        created_at     timestamptz NOT NULL,

                        CONSTRAINT ck_outbox_channel
                            CHECK (channel IN ('EMAIL', 'WEBHOOK')),

                        CONSTRAINT ck_outbox_priority_rank
                            CHECK (priority_rank BETWEEN 0 AND 3),

                        CONSTRAINT ck_outbox_kind
                            CHECK (kind IN ('INITIAL', 'RETRY', 'SWEEP', 'REPLAY'))
);

CREATE INDEX idx_outbox_unpublished
    ON outbox (priority_rank, available_at, id)
    WHERE published_at IS NULL;
