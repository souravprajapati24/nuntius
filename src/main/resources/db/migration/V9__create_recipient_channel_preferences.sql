CREATE TABLE recipient_channel_preferences (
                                               client_id     uuid NOT NULL REFERENCES api_clients (id),
                                               recipient_id  varchar(128) NOT NULL,
                                               channel       varchar(16) NOT NULL,
                                               opted_out     boolean NOT NULL,
                                               updated_at    timestamptz NOT NULL DEFAULT now(),

                                               PRIMARY KEY (client_id, recipient_id, channel),

                                               CONSTRAINT ck_preferences_channel
                                                   CHECK (channel IN ('EMAIL', 'WEBHOOK'))
);
