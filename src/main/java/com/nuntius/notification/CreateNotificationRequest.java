package com.nuntius.notification;

import tools.jackson.databind.JsonNode;

import java.util.List;

public record CreateNotificationRequest(
        String eventId,
        String eventType,
        String recipientId,
        String priority,
        List<String> channels,
        Destinations destinations,
        String templateId,
        JsonNode data) {

    public record Destinations(String email, String webhookUrl) {
    }
}