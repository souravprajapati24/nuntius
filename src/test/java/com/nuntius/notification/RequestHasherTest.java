package com.nuntius.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class RequestHasherTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final RequestHasher hasher = new RequestHasher();

    private CreateNotificationRequest parse(String json) throws Exception {
        return mapper.readValue(json, CreateNotificationRequest.class);
    }

    @Test
    void sameContentWithDifferentKeyOrderHasTheSameHash() throws Exception {
        CreateNotificationRequest a = parse("""
                {"eventId":"e1","eventType":"T","recipientId":"u","priority":"LOW","channels":["EMAIL"],
                 "destinations":{"email":"a@b.co"},"templateId":"t","data":{"a":1,"b":{"x":1,"y":2}}}
                """);
        CreateNotificationRequest b = parse("""
                {"templateId":"t","data":{"b":{"y":2,"x":1},"a":1},"channels":["EMAIL"],"priority":"LOW",
                 "recipientId":"u","eventType":"T","eventId":"e1","destinations":{"email":"a@b.co"}}
                """);

        assertThat(hasher.hash(a)).isEqualTo(hasher.hash(b)).matches("[0-9a-f]{64}");
    }

    @Test
    void differentContentHasADifferentHash() throws Exception {
        CreateNotificationRequest a = parse("""
                {"eventId":"e1","eventType":"T","recipientId":"u","priority":"LOW","channels":["EMAIL"],
                 "destinations":{"email":"a@b.co"},"templateId":"t","data":{"amount":100}}
                """);
        CreateNotificationRequest b = parse("""
                {"eventId":"e1","eventType":"T","recipientId":"u","priority":"LOW","channels":["EMAIL"],
                 "destinations":{"email":"a@b.co"},"templateId":"t","data":{"amount":101}}
                """);

        assertThat(hasher.hash(a)).isNotEqualTo(hasher.hash(b));
    }
}