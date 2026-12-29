package com.nuntius.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.nuntius.auth.IssuedKey;
import com.nuntius.support.AbstractIntegrationTest;
import com.nuntius.support.TestBodies;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.node.ObjectNode;

class CreateNotificationIT extends AbstractIntegrationTest {

    @Test
    void createCommitsNotificationDeliveriesAndOutboxRowsBeforeResponding() throws Exception {
        IssuedKey client = newClient();

        MvcResult result = postNotification(client.apiKey(), "order-123", TestBodies.valid().toString())
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.notificationId").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn();
        String idText = JsonPath.read(result.getResponse().getContentAsString(), "$.notificationId");
        UUID id = UUID.fromString(idText);

        assertThat(countWithId("SELECT count(*) FROM notifications WHERE id = :id AND overall_status = 'ACCEPTED' "
                + "AND char_length(request_hash) = 64 AND priority = 'HIGH' AND idempotency_key = 'order-123'", id))
                .isEqualTo(1);
        assertThat(countWithId("SELECT count(*) FROM deliveries WHERE notification_id = :id AND state = 'PENDING' "
                + "AND template_version = 1 AND max_attempts = 5 AND attempt_count = 0", id))
                .isEqualTo(2);
        assertThat(countWithId("SELECT count(*) FROM outbox o JOIN deliveries d ON d.id = o.delivery_id "
                + "WHERE d.notification_id = :id AND o.kind = 'INITIAL' AND o.priority_rank = 1 "
                + "AND o.published_at IS NULL", id))
                .isEqualTo(2);
        assertThat(countWithId("SELECT count(*) FROM delivery_attempts a JOIN deliveries d ON d.id = a.delivery_id "
                + "WHERE d.notification_id = :id", id))
                .isZero();
    }

    @Test
    void priorityIsStoredAsTheOutboxRank() throws Exception {
        IssuedKey client = newClient();
        ObjectNode body = TestBodies.valid();
        body.put("priority", "CRITICAL");
        body.putArray("channels").add("EMAIL");

        String response = postNotification(client.apiKey(), "crit-1", body.toString())
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(response, "$.notificationId"));

        assertThat(countWithId("SELECT count(*) FROM outbox o JOIN deliveries d ON d.id = o.delivery_id "
                + "WHERE d.notification_id = :id AND o.priority_rank = 0 AND o.channel = 'EMAIL'", id))
                .isEqualTo(1);
    }

    static Stream<Arguments> invalidBodies() {
        return Stream.of(
                invalid("missing eventId", b -> b.remove("eventId"), "eventId"),
                invalid("bad eventType", b -> b.put("eventType", "bad type"), "eventType"),
                invalid("missing recipientId", b -> b.remove("recipientId"), "recipientId"),
                invalid("unknown priority", b -> b.put("priority", "URGENT"), "priority"),
                invalid("unknown channel", b -> b.putArray("channels").add("SMS"), "channels[0]"),
                invalid("duplicate channels", b -> b.putArray("channels").add("EMAIL").add("EMAIL"), "channels"),
                invalid("empty channels", b -> b.putArray("channels"), "channels"),
                invalid("http webhook url", b -> ((ObjectNode) b.get("destinations")).put("webhookUrl", "http://x.example/h"),
                        "destinations.webhookUrl"),
                invalid("missing email", b -> ((ObjectNode) b.get("destinations")).remove("email"), "destinations.email"),
                invalid("missing templateId", b -> b.remove("templateId"), "templateId"),
                invalid("data is a string", b -> b.put("data", "text"), "data"));
    }

    private static Arguments invalid(String name, Consumer<ObjectNode> mutation, String field) {
        return Arguments.of(name, mutation, field);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBodies")
    void invalidRequestReturns400NamingTheFieldAndStoresNothing(
            String name, Consumer<ObjectNode> mutation, String field) throws Exception {
        IssuedKey client = newClient();
        ObjectNode body = TestBodies.valid();
        mutation.accept(body);

        postNotification(client.apiKey(), "k-invalid", body.toString())
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields[*].field", hasItem(field)));

        assertThat(notificationsOf(client.clientId())).isZero();
    }

    @Test
    void missingIdempotencyKeyReturns400() throws Exception {
        IssuedKey client = newClient();

        postNotification(client.apiKey(), null, TestBodies.valid().toString())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field", hasItem("Idempotency-Key")));

        assertThat(notificationsOf(client.clientId())).isZero();
    }

    @Test
    void emptyBodyReturns400NamingTheBody() throws Exception {
        IssuedKey client = newClient();

        postNotification(client.apiKey(), "k-empty", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[*].field", hasItem("body")));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        IssuedKey client = newClient();

        postNotification(client.apiKey(), "k-malformed", "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        assertThat(notificationsOf(client.clientId())).isZero();
    }

    @Test
    void nonJsonContentTypeReturns415() throws Exception {
        IssuedKey client = newClient();

        mvc.perform(post("/api/v1/notifications")
                        .header("Authorization", "Bearer " + client.apiKey())
                        .header("Idempotency-Key", "k-415")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void repeatedIdempotencyKeyWithSameBodyReturnsOriginalNotification()
            throws Exception {
        IssuedKey client = newClient();
        createNotification(client.apiKey(), "same-key");
        postNotification(client.apiKey(), "same-key", TestBodies.valid().toString())
                .andExpect(status().isAccepted())
                .andExpect(header().string("Idempotent-Replayed", "true"));
        assertThat(notificationsOf(client.clientId())).isEqualTo(1);
    }

    @Test
    void idempotencyKeysAreScopedPerClient() throws Exception {
        IssuedKey first = newClient();
        IssuedKey second = newClient();

        createNotification(first.apiKey(), "shared-key");
        createNotification(second.apiKey(), "shared-key");

        assertThat(notificationsOf(first.clientId())).isEqualTo(1);
        assertThat(notificationsOf(second.clientId())).isEqualTo(1);
    }

    @Test
    void storedDataAndDestinationsAreRetained() throws Exception {
        IssuedKey client = newClient();
        UUID id = createNotification(client.apiKey(), "data-1");

        String amount = jdbc.sql("SELECT data ->> 'amount' FROM notifications WHERE id = :id")
                .param("id", id).query(String.class).single();
        String email = jdbc.sql("SELECT destinations ->> 'email' FROM notifications WHERE id = :id")
                .param("id", id).query(String.class).single();

        assertThat(amount).isEqualTo("2499");
        assertThat(email).isEqualTo("alex@example.test");
    }
}