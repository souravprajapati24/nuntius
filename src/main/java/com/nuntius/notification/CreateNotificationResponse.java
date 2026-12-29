package com.nuntius.notification;

import java.time.Instant;
import java.util.UUID;

public record CreateNotificationResponse(UUID notificationId, String status, Instant createdAt) {
}