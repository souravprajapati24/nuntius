CREATE TABLE templates (
                           id            uuid PRIMARY KEY,
                           client_id     uuid NOT NULL REFERENCES api_clients (id),
                           name          varchar(128) NOT NULL,
                           channel       varchar(16) NOT NULL,
                           version       integer NOT NULL,
                           subject       varchar(255),
                           body          text NOT NULL,
                           content_type  varchar(16) NOT NULL DEFAULT 'TEXT',
                           created_at    timestamptz NOT NULL DEFAULT now(),

                           CONSTRAINT uq_templates_client_name_channel_version
                               UNIQUE (client_id, name, channel, version),

                           CONSTRAINT ck_templates_channel
                               CHECK (channel IN ('EMAIL', 'WEBHOOK')),

                           CONSTRAINT ck_templates_content_type
                               CHECK (content_type IN ('TEXT', 'HTML', 'JSON'))
);
