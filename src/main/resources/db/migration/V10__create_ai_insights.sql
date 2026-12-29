CREATE TABLE ai_insights (
                             id              uuid PRIMARY KEY,
                             client_id       uuid REFERENCES api_clients (id),
                             event_type      varchar(64),
                             kind            varchar(32) NOT NULL,
                             window_start    timestamptz,
                             window_end      timestamptz,
                             observed_rate   double precision,
                             baseline        double precision,
                             threshold       double precision,
                             status          varchar(16) NOT NULL,
                             explanation     jsonb,
                             prompt_version  varchar(64),
                             model_id        varchar(128),
                             tokens_in       integer,
                             tokens_out      integer,
                             latency_ms      bigint,
                             created_at      timestamptz NOT NULL DEFAULT now(),

                             CONSTRAINT ck_ai_insights_kind
                                 CHECK (kind IN ('STORM_ALERT', 'CHANNEL_RECOMMENDATION')),

                             CONSTRAINT ck_ai_insights_status
                                 CHECK (status IN ('ALERT_ONLY', 'EXPLAINED', 'AI_FAILED'))
);
