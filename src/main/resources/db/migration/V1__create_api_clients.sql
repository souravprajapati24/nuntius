CREATE TABLE api_clients (
                             id          uuid PRIMARY KEY,
                             name        varchar(100) NOT NULL,
                             created_at  timestamptz NOT NULL DEFAULT now(),

                             CONSTRAINT uq_api_clients_name UNIQUE (name)
);
