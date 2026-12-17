CREATE TABLE deliveries (
                            id                uuid PRIMARY KEY,
                            notification_id   uuid NOT NULL REFERENCES notifications (id),
                            channel           varchar(16) NOT NULL,
                            destination       text NOT NULL,
                            template_version  integer NOT NULL,
                            state             varchar(24) NOT NULL,
                            attempt_count     integer NOT NULL DEFAULT 0,
                            max_attempts      integer NOT NULL DEFAULT 5,
                            next_attempt_at   timestamptz NOT NULL,
                            lease_owner       varchar(128),
                            lease_expires_at  timestamptz,
                            last_error_class  varchar(32),
                            last_error_detail varchar(512),
                            created_at        timestamptz NOT NULL,
                            updated_at        timestamptz NOT NULL,
                            terminal_at       timestamptz,

                            CONSTRAINT uq_deliveries_notification_channel
                                UNIQUE (notification_id, channel),

                            CONSTRAINT ck_deliveries_channel
                                CHECK (channel IN ('EMAIL', 'WEBHOOK')),

                            CONSTRAINT ck_deliveries_state
                                CHECK (state IN (
                                                 'PENDING',
                                                 'PROCESSING',
                                                 'RETRY_SCHEDULED',
                                                 'PROVIDER_ACCEPTED',
                                                 'FAILED',
                                                 'DEAD_LETTERED',
                                                 'SKIPPED_OPT_OUT'
                                    ))
);

CREATE INDEX idx_deliveries_lease_expiry
    ON deliveries (lease_expires_at)
    WHERE state = 'PROCESSING';
