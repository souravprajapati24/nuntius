package com.nuntius.notification;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.nuntius.platform.DbTime;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {

    public record NewNotification(
            UUID id,
            UUID clientId,
            String idempotencyKey,
            String requestHash,
            String eventId,
            String eventType,
            String recipientId,
            String priority,
            String templateName,
            String dataJson,
            String destinationsJson,
            String overallStatus,
            Instant createdAt) {
    }

    public record NewDelivery(
            UUID id,
            String channel,
            String destination,
            int templateVersion,
            String state,
            int maxAttempts,
            Instant terminalAt) {
    }

    public record NotificationRow(
            UUID id,
            String eventId,
            String eventType,
            String recipientId,
            String priority,
            String overallStatus,
            Instant createdAt) {
    }

    public record DeliveryRow(
            UUID id,
            String channel,
            String state,
            int attemptCount,
            int templateVersion,
            String lastErrorClass) {
    }

    public record AttemptRow(
            UUID deliveryId,
            int attemptNo,
            Instant startedAt,
            Instant finishedAt,
            String outcome,
            String providerStatus,
            String providerResponse,
            Long latencyMs) {
    }

    public record ExistingIdempotency(
            UUID id,
            String requestHash,
            Instant createdAt) {
    }

    private final JdbcClient jdbc;

    public NotificationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }


    public Optional<ExistingIdempotency> findByIdempotencyKey(
            UUID clientId, String idempotencyKey) {

        return jdbc.sql("""
                    SELECT id, request_hash, created_at
                    FROM notifications
                    WHERE client_id = :clientId
                      AND idempotency_key = :idempotencyKey
                    """)
                .param("clientId", clientId)
                .param("idempotencyKey", idempotencyKey)
                .query((rs, rowNum) -> new ExistingIdempotency(
                        rs.getObject("id", UUID.class),
                        rs.getString("request_hash"),
                        DbTime.read(rs, "created_at")))
                .optional();
    }



    public Optional<UUID> insertNotificationIfAbsent(NewNotification n) {
        return jdbc.sql("""
                    INSERT INTO notifications (
                        id, client_id, idempotency_key, request_hash, event_id, event_type, recipient_id,
                        priority, template_name, data, destinations, overall_status, created_at, updated_at)
                    VALUES (
                        :id, :clientId, :idempotencyKey, :requestHash, :eventId, :eventType, :recipientId,
                        :priority, :templateName, CAST(:data AS jsonb), CAST(:destinations AS jsonb),
                        :overallStatus, :createdAt, :createdAt)
                    ON CONFLICT (client_id, idempotency_key) DO NOTHING
                    RETURNING id
                    """)
                .param("id", n.id())
                .param("clientId", n.clientId())
                .param("idempotencyKey", n.idempotencyKey())
                .param("requestHash", n.requestHash())
                .param("eventId", n.eventId())
                .param("eventType", n.eventType())
                .param("recipientId", n.recipientId())
                .param("priority", n.priority())
                .param("templateName", n.templateName())
                .param("data", n.dataJson())
                .param("destinations", n.destinationsJson())
                .param("overallStatus", n.overallStatus())
                .param("createdAt", DbTime.toDb(n.createdAt()))
                .query((rs, rowNum) -> rs.getObject("id", UUID.class))
                .optional();
    }

    public void insertDelivery(UUID notificationId, NewDelivery d, Instant now) {
        jdbc.sql("""
                        INSERT INTO deliveries (
                            id, notification_id, channel, destination, template_version, state,
                            attempt_count, max_attempts, next_attempt_at, created_at, updated_at, terminal_at)
                        VALUES (
                            :id, :notificationId, :channel, :destination, :templateVersion, :state,
                            0, :maxAttempts, :now, :now, :now, CAST(:terminalAt AS timestamptz))
                        """)
                .param("id", d.id())
                .param("notificationId", notificationId)
                .param("channel", d.channel())
                .param("destination", d.destination())
                .param("templateVersion", d.templateVersion())
                .param("state", d.state())
                .param("maxAttempts", d.maxAttempts())
                .param("now", DbTime.toDb(now))
                .param("terminalAt", DbTime.toDb(d.terminalAt()))
                .update();
    }

    public void insertOutbox(UUID deliveryId, String channel, int priorityRank, Instant now) {
        jdbc.sql("""
                        INSERT INTO outbox (delivery_id, channel, priority_rank, kind, available_at, created_at)
                        VALUES (:deliveryId, :channel, :priorityRank, 'INITIAL', :now, :now)
                        """)
                .param("deliveryId", deliveryId)
                .param("channel", channel)
                .param("priorityRank", priorityRank)
                .param("now", DbTime.toDb(now))
                .update();
    }

    public Optional<NotificationRow> findNotification(UUID id, UUID clientId) {
        return jdbc.sql("""
                        SELECT id, event_id, event_type, recipient_id, priority, overall_status, created_at
                        FROM notifications
                        WHERE id = :id AND client_id = :clientId
                        """)
                .param("id", id)
                .param("clientId", clientId)
                .query((rs, rowNum) -> new NotificationRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("event_id"),
                        rs.getString("event_type"),
                        rs.getString("recipient_id"),
                        rs.getString("priority"),
                        rs.getString("overall_status"),
                        DbTime.read(rs, "created_at")))
                .optional();
    }

    public List<DeliveryRow> findDeliveries(UUID notificationId) {
        return jdbc.sql("""
                        SELECT id, channel, state, attempt_count, template_version, last_error_class
                        FROM deliveries
                        WHERE notification_id = :notificationId
                        ORDER BY channel
                        """)
                .param("notificationId", notificationId)
                .query((rs, rowNum) -> new DeliveryRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("channel"),
                        rs.getString("state"),
                        rs.getInt("attempt_count"),
                        rs.getInt("template_version"),
                        rs.getString("last_error_class")))
                .list();
    }

    public List<AttemptRow> findAttempts(Collection<UUID> deliveryIds) {
        return jdbc.sql("""
                        SELECT delivery_id, attempt_no, started_at, finished_at, outcome,
                               provider_status, provider_response, latency_ms
                        FROM delivery_attempts
                        WHERE delivery_id IN (:deliveryIds)
                        ORDER BY delivery_id, attempt_no
                        """)
                .param("deliveryIds", deliveryIds)
                .query((rs, rowNum) -> new AttemptRow(
                        rs.getObject("delivery_id", UUID.class),
                        rs.getInt("attempt_no"),
                        DbTime.read(rs, "started_at"),
                        DbTime.read(rs, "finished_at"),
                        rs.getString("outcome"),
                        rs.getString("provider_status"),
                        rs.getString("provider_response"),
                        rs.getObject("latency_ms", Long.class)))
                .list();
    }
}