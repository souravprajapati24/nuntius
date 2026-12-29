package com.nuntius.notification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NotificationStatusResponse(
        UUID notificationId,
        String eventId,
        String eventType,
        String recipientId,
        String priority,
        String overallStatus,
        Instant createdAt,
        List<DeliveryView> deliveries) {

    public record DeliveryView(
            String channel,
            String state,
            int attemptCount,
            int templateVersion,
            String lastErrorClass,
            List<AttemptView> attempts) {
    }

    public record AttemptView(
            int attemptNo,
            Instant startedAt,
            Instant finishedAt,
            String outcome,
            String providerStatus,
            String providerResponse,
            Long latencyMs) {
    }
}
