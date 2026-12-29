package com.nuntius.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

import com.nuntius.platform.DbTime;
import com.nuntius.platform.UuidV7;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
public class KeyAdminService {

    private static final Pattern CLIENT_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9 _.-]{0,99}$");

    private final JdbcClient jdbc;
    private final KeyGenerator generator;
    private final Clock clock;

    public KeyAdminService(JdbcClient jdbc, KeyGenerator generator, Clock clock) {
        this.jdbc = jdbc;
        this.generator = generator;
        this.clock = clock;
    }

    @Transactional
    public IssuedKey createClient(String name) {
        String clientName = requireValidName(name);
        UUID clientId = UuidV7.next();
        Instant now = clock.instant();
        try {
            jdbc.sql("INSERT INTO api_clients (id, name, created_at) VALUES (:id, :name, :now)")
                    .param("id", clientId)
                    .param("name", clientName)
                    .param("now", DbTime.toDb(now))
                    .update();
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException(
                    "Client '" + clientName + "' already exists; use rotate-client to issue a new key.");
        }
        return insertClientKey(clientId, clientName, now);
    }

    @Transactional
    public IssuedKey createOperatorKey() {
        Long active = jdbc.sql("SELECT count(*) FROM api_keys WHERE role = 'OPERATOR' AND status = 'ACTIVE'")
                .query(Long.class).single();
        if (active != null && active > 0) {
            throw new IllegalStateException("An active operator key already exists; use rotate-operator.");
        }
        return insertOperatorKey(clock.instant());
    }

    @Transactional
    public IssuedKey rotateClientKey(String name) {
        String clientName = requireValidName(name);
        UUID clientId = jdbc.sql("SELECT id FROM api_clients WHERE name = :name")
                .param("name", clientName)
                .query((rs, rowNum) -> rs.getObject("id", UUID.class))
                .optional()
                .orElseThrow(() -> new IllegalArgumentException("Client '" + clientName + "' does not exist."));
        Instant now = clock.instant();
        jdbc.sql("""
                        UPDATE api_keys SET status = 'REVOKED', revoked_at = :now
                        WHERE client_id = :clientId AND status = 'ACTIVE'
                        """)
                .param("now", DbTime.toDb(now))
                .param("clientId", clientId)
                .update();
        return insertClientKey(clientId, clientName, now);
    }

    @Transactional
    public IssuedKey rotateOperatorKey() {
        Instant now = clock.instant();
        jdbc.sql("UPDATE api_keys SET status = 'REVOKED', revoked_at = :now WHERE role = 'OPERATOR' AND status = 'ACTIVE'")
                .param("now", DbTime.toDb(now))
                .update();
        return insertOperatorKey(now);
    }

    private IssuedKey insertClientKey(UUID clientId, String clientName, Instant now) {
        GeneratedKey key = generator.generate();
        jdbc.sql("""
                        INSERT INTO api_keys (id, client_id, role, key_prefix, key_hash, status, created_at)
                        VALUES (:id, :clientId, 'CLIENT', :prefix, :hash, 'ACTIVE', :now)
                        """)
                .param("id", UuidV7.next())
                .param("clientId", clientId)
                .param("prefix", key.prefix())
                .param("hash", key.secretHash())
                .param("now", DbTime.toDb(now))
                .update();
        return new IssuedKey(Role.CLIENT, clientId, clientName, key.prefix(), key.fullKey());
    }

    private IssuedKey insertOperatorKey(Instant now) {
        GeneratedKey key = generator.generate();
        jdbc.sql("""
                        INSERT INTO api_keys (id, client_id, role, key_prefix, key_hash, status, created_at)
                        VALUES (:id, NULL, 'OPERATOR', :prefix, :hash, 'ACTIVE', :now)
                        """)
                .param("id", UuidV7.next())
                .param("prefix", key.prefix())
                .param("hash", key.secretHash())
                .param("now", DbTime.toDb(now))
                .update();
        return new IssuedKey(Role.OPERATOR, null, null, key.prefix(), key.fullKey());
    }

    private static String requireValidName(String name) {
        if (name == null || !CLIENT_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Client name must be 1-100 characters: letters, digits, space, '_', '.', '-' (starting with a letter or digit).");
        }
        return name;
    }
}