CREATE TABLE dead_letters (
                              id               uuid PRIMARY KEY,
                              delivery_id      uuid NOT NULL REFERENCES deliveries (id),
                              reason           varchar(32) NOT NULL,
                              attempts         integer NOT NULL,
                              dead_lettered_at timestamptz NOT NULL,
                              replayed_at      timestamptz,
                              replayed_by      varchar(128),

                              CONSTRAINT ck_dead_letters_reason
                                  CHECK (reason IN ('RETRIES_EXHAUSTED', 'LEASE_EXHAUSTED'))
);

CREATE INDEX idx_dead_letters_open
    ON dead_letters (dead_lettered_at)
    WHERE replayed_at IS NULL;
