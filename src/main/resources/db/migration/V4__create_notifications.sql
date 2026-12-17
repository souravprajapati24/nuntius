CREATE TABLE notifications (
                               id               uuid PRIMARY KEY,
                               client_id        uuid NOT NULL REFERENCES api_clients (id),
                               idempotency_key  varchar(255) NOT NULL,
                               request_hash     varchar(64) NOT NULL,
                               event_id         varchar(128) NOT NULL,
                               event_type       varchar(64) NOT NULL,
                               recipient_id     varchar(128) NOT NULL,
                               priority         varchar(16) NOT NULL,
                               template_name    varchar(128) NOT NULL,
                               data             jsonb NOT NULL,
                               destinations     jsonb NOT NULL,
                               overall_status   varchar(24) NOT NULL,
                               created_at       timestamptz NOT NULL,
                               updated_at       timestamptz NOT NULL,

                               CONSTRAINT uq_notifications_client_idempotency
                                   UNIQUE (client_id, idempotency_key),

                               CONSTRAINT ck_notifications_priority
                                   CHECK (priority IN ('CRITICAL', 'HIGH', 'NORMAL', 'LOW')),

                               CONSTRAINT ck_notifications_status
                                   CHECK (overall_status IN (
                                                             'ACCEPTED', 'COMPLETED', 'PARTIALLY_COMPLETED', 'FAILED'
                                       ))
);

CREATE INDEX idx_notifications_client_created
    ON notifications (client_id, created_at DESC);

CREATE INDEX idx_notifications_created_at
    ON notifications (created_at);
