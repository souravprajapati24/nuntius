CREATE TABLE api_keys (
                          id          uuid PRIMARY KEY,
                          client_id   uuid REFERENCES api_clients (id),
                          role        varchar(16) NOT NULL,
                          key_prefix  varchar(16) NOT NULL,
                          key_hash    varchar(64) NOT NULL,
                          status      varchar(16) NOT NULL,
                          created_at  timestamptz NOT NULL DEFAULT now(),
                          revoked_at  timestamptz,

                          CONSTRAINT uq_api_keys_prefix UNIQUE (key_prefix),
                          CONSTRAINT ck_api_keys_role CHECK (role IN ('CLIENT', 'OPERATOR')),
                          CONSTRAINT ck_api_keys_status CHECK (status IN ('ACTIVE', 'REVOKED')),
                          CONSTRAINT ck_api_keys_role_client CHECK (
                              (role = 'CLIENT' AND client_id IS NOT NULL)
                                  OR
                              (role = 'OPERATOR' AND client_id IS NULL)
                              )
);

CREATE INDEX idx_api_keys_client ON api_keys (client_id);
