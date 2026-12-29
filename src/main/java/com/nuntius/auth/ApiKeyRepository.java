package com.nuntius.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ApiKeyRepository {

    private final JdbcClient jdbc;

    public ApiKeyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<ApiKeyRecord> findByPrefix(String prefix) {
        return jdbc.sql("""
                        SELECT id, client_id, role, key_hash, status
                        FROM api_keys
                        WHERE key_prefix = :prefix
                        """)
                .param("prefix", prefix)
                .query((rs, rowNum) -> new ApiKeyRecord(
                        rs.getObject("id", UUID.class),
                        rs.getObject("client_id", UUID.class),
                        Role.valueOf(rs.getString("role")),
                        rs.getString("key_hash"),
                        rs.getString("status")))
                .optional();
    }
}
