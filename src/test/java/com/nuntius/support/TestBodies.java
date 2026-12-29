package com.nuntius.support;


import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

public final class TestBodies {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TestBodies() {
    }

    public static ObjectNode valid() {
        ObjectNode body = MAPPER.createObjectNode();
        body.put("eventId", "order-123");
        body.put("eventType", "ORDER_CONFIRMED");
        body.put("recipientId", "user-456");
        body.put("priority", "HIGH");
        body.putArray("channels").add("EMAIL").add("WEBHOOK");
        ObjectNode destinations = body.putObject("destinations");
        destinations.put("email", "alex@example.test");
        destinations.put("webhookUrl", "https://hooks.shop.example/orders");
        body.put("templateId", "order-confirmation");
        ObjectNode data = body.putObject("data");
        data.put("orderNumber", "ORD-123");
        data.put("amount", 2499);
        return body;
    }
}
