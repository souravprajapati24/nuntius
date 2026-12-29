CREATE TABLE delivery_attempts (
                                   id                 uuid PRIMARY KEY,
                                   delivery_id        uuid NOT NULL REFERENCES deliveries (id),
                                   attempt_no         integer NOT NULL,
                                   started_at         timestamptz NOT NULL,
                                   finished_at        timestamptz,
                                   outcome            varchar(24),
                                   provider_status    varchar(64),
                                   provider_response  varchar(512),
                                   latency_ms         bigint,
                                   worker_id          varchar(128),

                                   CONSTRAINT uq_delivery_attempts_delivery_attempt_no
                                       UNIQUE (delivery_id, attempt_no),

                                   CONSTRAINT ck_delivery_attempts_outcome
                                       CHECK (outcome IS NULL OR outcome IN (
                                                                             'PROVIDER_ACCEPTED',
                                                                             'TRANSIENT_FAILURE',
                                                                             'PERMANENT_FAILURE',
                                                                             'TEMPLATE_ERROR',
                                                                             'BLOCKED_ADDRESS',
                                                                             'INTERRUPTED'
                                           ))
);
