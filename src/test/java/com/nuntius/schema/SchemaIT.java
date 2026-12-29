package com.nuntius.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import com.nuntius.auth.IssuedKey;
import com.nuntius.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class SchemaIT extends AbstractIntegrationTest {

    @Test
    void migrationCreatesEveryTable() {
        List<String> tables = jdbc.sql(
                        "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'")
                .query(String.class).list();

        assertThat(tables).contains(
                "api_clients", "api_keys", "templates", "notifications", "deliveries",
                "delivery_attempts", "outbox", "dead_letters", "recipient_channel_preferences",
                "ai_insights", "flyway_schema_history");
    }

    @Test
    void migrationCreatesTheRequiredUniqueConstraintsAndIndexes() {
        List<String> indexes = jdbc.sql("SELECT indexname FROM pg_indexes WHERE schemaname = 'public'")
                .query(String.class).list();

        assertThat(indexes).contains(
                "uq_notifications_client_idempotency",
                "uq_deliveries_notification_channel",
                "uq_delivery_attempts_delivery_attempt_no",
                "uq_templates_client_name_channel_version",
                "uq_api_keys_prefix",
                "idx_notifications_client_created",
                "idx_notifications_created_at",
                "idx_deliveries_lease_expiry",
                "idx_outbox_unpublished",
                "idx_dead_letters_open");
    }

    @Test
    void databaseRejectsTheSameIdempotencyKeyForTheSameClient() {
        IssuedKey client = newClient();
        insertNotification(client.clientId(), "dup-key");

        assertThatThrownBy(() -> insertNotification(client.clientId(), "dup-key"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void databaseAllowsTheSameKeyForDifferentClients() {
        insertNotification(newClient().clientId(), "shared");
        insertNotification(newClient().clientId(), "shared");
    }

    @Test
    void databaseRejectsAnInvalidPriority() {
        IssuedKey client = newClient();

        assertThatThrownBy(() -> jdbc.sql("""
                        INSERT INTO notifications (id, client_id, idempotency_key, request_hash, event_id, event_type,
                            recipient_id, priority, template_name, data, destinations, overall_status, created_at, updated_at)
                        VALUES (:id, :client, 'k', 'h', 'e', 'T', 'u', 'URGENT', 't', '{}'::jsonb, '{}'::jsonb,
                            'ACCEPTED', now(), now())
                        """)
                .param("id", UUID.randomUUID()).param("client", client.clientId()).update())
                .isInstanceOf(Exception.class);
    }

    private void insertNotification(UUID clientId, String idempotencyKey) {
        jdbc.sql("""
                        INSERT INTO notifications (id, client_id, idempotency_key, request_hash, event_id, event_type,
                            recipient_id, priority, template_name, data, destinations, overall_status, created_at, updated_at)
                        VALUES (:id, :client, :key, 'h', 'e', 'T', 'u', 'LOW', 't', '{}'::jsonb, '{}'::jsonb,
                            'ACCEPTED', now(), now())
                        """)
                .param("id", UUID.randomUUID())
                .param("client", clientId)
                .param("key", idempotencyKey)
                .update();
    }
}