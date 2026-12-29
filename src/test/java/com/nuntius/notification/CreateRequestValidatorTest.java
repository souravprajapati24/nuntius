package com.nuntius.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.nuntius.platform.error.FieldViolation;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

class CreateRequestValidatorTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final CreateRequestValidator validator = new CreateRequestValidator(mapper);

    private ObjectNode data() {
        ObjectNode data = mapper.createObjectNode();
        data.put("orderNumber", "ORD-1");
        return data;
    }

    private CreateNotificationRequest valid() {
        return new CreateNotificationRequest(
                "order-1", "ORDER_CONFIRMED", "user-1", "HIGH",
                List.of("EMAIL", "WEBHOOK"),
                new CreateNotificationRequest.Destinations("alex@example.test", "https://hooks.example.test/x"),
                "order-confirmation", data());
    }

    private List<String> fieldsOf(String key, CreateNotificationRequest request) {
        return validator.validate(key, request).stream().map(FieldViolation::field).toList();
    }

    @Test
    void validRequestHasNoViolations() {
        assertThat(validator.validate("key-1", valid())).isEmpty();
    }

    @Test
    void dataIsOptional() {
        CreateNotificationRequest r = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("EMAIL"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "tpl", null);

        assertThat(validator.validate("k", r)).isEmpty();
    }

    @Test
    void missingOrBlankIdempotencyKeyIsReported() {
        assertThat(fieldsOf(null, valid())).containsExactly("Idempotency-Key");
        assertThat(fieldsOf("  ", valid())).containsExactly("Idempotency-Key");
        assertThat(fieldsOf("x".repeat(256), valid())).containsExactly("Idempotency-Key");
    }

    @Test
    void missingBodyIsReported() {
        assertThat(fieldsOf("k", null)).containsExactly("body");
    }

    @Test
    void namesEveryMissingRequiredField() {
        CreateNotificationRequest empty = new CreateNotificationRequest(null, null, null, null, null, null, null, null);

        assertThat(fieldsOf("k", empty))
                .containsExactlyInAnyOrder("eventId", "eventType", "recipientId", "priority", "channels", "templateId");
    }

    @Test
    void rejectsBadEventTypeAndTooLongValues() {
        CreateNotificationRequest r = new CreateNotificationRequest(
                "e".repeat(129), "bad type", "u".repeat(129), "HIGH", List.of("EMAIL"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "tpl", null);

        assertThat(fieldsOf("k", r)).containsExactlyInAnyOrder("eventId", "eventType", "recipientId");
    }

    @Test
    void rejectsUnknownPriorityAndLowercaseValues() {
        CreateNotificationRequest r = new CreateNotificationRequest(
                "e", "T", "u", "urgent", List.of("email"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "tpl", null);

        assertThat(fieldsOf("k", r)).containsExactlyInAnyOrder("priority", "channels[0]");
    }

    @Test
    void rejectsDuplicateAndEmptyChannels() {
        CreateNotificationRequest duplicate = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("EMAIL", "EMAIL"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "tpl", null);
        CreateNotificationRequest none = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of(), null, "tpl", null);

        assertThat(fieldsOf("k", duplicate)).containsExactly("channels");
        assertThat(fieldsOf("k", none)).containsExactly("channels");
    }

    @Test
    void requiresADestinationForEveryRequestedChannel() {
        CreateNotificationRequest noDestinations = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("EMAIL", "WEBHOOK"), null, "tpl", null);

        assertThat(fieldsOf("k", noDestinations))
                .containsExactlyInAnyOrder("destinations.email", "destinations.webhookUrl");
    }

    @Test
    void doesNotRequireADestinationForChannelsThatWereNotRequested() {
        CreateNotificationRequest emailOnly = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("EMAIL"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "tpl", null);

        assertThat(validator.validate("k", emailOnly)).isEmpty();
    }

    @Test
    void rejectsInvalidEmailAddresses() {
        for (String email : List.of("no-at-sign", "a@b", "a b@c.co", "@c.co")) {
            CreateNotificationRequest r = new CreateNotificationRequest(
                    "e", "T", "u", "LOW", List.of("EMAIL"),
                    new CreateNotificationRequest.Destinations(email, null), "tpl", null);
            assertThat(fieldsOf("k", r)).as(email).containsExactly("destinations.email");
        }
    }

    @Test
    void rejectsNonHttpsOrMalformedWebhookUrls() {
        for (String url : List.of("http://hooks.example.test/x", "ftp://hooks.example.test", "hooks.example.test/x",
                "https:///nohost", "https://exa mple.test", "//hooks.example.test")) {
            CreateNotificationRequest r = new CreateNotificationRequest(
                    "e", "T", "u", "LOW", List.of("WEBHOOK"),
                    new CreateNotificationRequest.Destinations(null, url), "tpl", null);
            assertThat(fieldsOf("k", r)).as(url).containsExactly("destinations.webhookUrl");
        }
    }

    @Test
    void acceptsAnHttpsUrlWithPortAndQuery() {
        CreateNotificationRequest r = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("WEBHOOK"),
                new CreateNotificationRequest.Destinations(null, "HTTPS://hooks.example.test:8443/x?y=1"), "tpl", null);

        assertThat(validator.validate("k", r)).isEmpty();
    }

    @Test
    void dataMustBeAnObjectUnder32Kb() {
        JsonNode array = mapper.createArrayNode().add(1);
        ObjectNode big = mapper.createObjectNode();
        big.put("blob", "x".repeat(CreateRequestValidator.MAX_DATA_BYTES + 1));

        CreateNotificationRequest notObject = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("EMAIL"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "tpl", array);
        CreateNotificationRequest tooBig = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("EMAIL"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "tpl", big);

        assertThat(fieldsOf("k", notObject)).containsExactly("data");
        assertThat(fieldsOf("k", tooBig)).containsExactly("data");
    }

    @Test
    void rejectsBadTemplateIds() {
        CreateNotificationRequest r = new CreateNotificationRequest(
                "e", "T", "u", "LOW", List.of("EMAIL"),
                new CreateNotificationRequest.Destinations("a@b.co", null), "has space", null);

        assertThat(fieldsOf("k", r)).containsExactly("templateId");
    }
}