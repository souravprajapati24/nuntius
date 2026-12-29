package com.nuntius.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.nuntius.auth.IssuedKey;
import com.nuntius.support.AbstractIntegrationTest;
import com.nuntius.support.TestBodies;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.node.ObjectNode;

@TestPropertySource(properties =
        "app.fixtures.opted-out=user-email-out:EMAIL,user-all-out:EMAIL,user-all-out:WEBHOOK")
class OptOutFixtureIT extends AbstractIntegrationTest {

    private UUID create(IssuedKey client, String recipientId, String key) throws Exception {
        ObjectNode body = TestBodies.valid();
        body.put("recipientId", recipientId);
        String response = postNotification(client.apiKey(), key, body.toString())
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(response, "$.notificationId"));
    }

    private String stateOf(UUID notificationId, String channel) {
        return jdbc.sql("SELECT state FROM deliveries WHERE notification_id = :id AND channel = :channel")
                .param("id", notificationId).param("channel", channel)
                .query(String.class).single();
    }

    @Test
    void optedOutChannelIsSkippedAndOnlyTheOtherChannelIsQueued() throws Exception {
        IssuedKey client = newClient();

        UUID id = create(client, "user-email-out", "opt-1");

        assertThat(stateOf(id, "EMAIL")).isEqualTo("SKIPPED_OPT_OUT");
        assertThat(stateOf(id, "WEBHOOK")).isEqualTo("PENDING");
        assertThat(countWithId("SELECT count(*) FROM deliveries WHERE notification_id = :id "
                + "AND channel = 'EMAIL' AND terminal_at IS NOT NULL", id)).isEqualTo(1);
        assertThat(countWithId("SELECT count(*) FROM outbox o JOIN deliveries d ON d.id = o.delivery_id "
                + "WHERE d.notification_id = :id", id)).isEqualTo(1);
        assertThat(jdbc.sql("SELECT overall_status FROM notifications WHERE id = :id")
                .param("id", id).query(String.class).single()).isEqualTo("ACCEPTED");
    }

    @Test
    void whenEveryChannelIsOptedOutTheRequestIsAcceptedButNothingIsQueued() throws Exception {
        IssuedKey client = newClient();

        UUID id = create(client, "user-all-out", "opt-2");

        assertThat(stateOf(id, "EMAIL")).isEqualTo("SKIPPED_OPT_OUT");
        assertThat(stateOf(id, "WEBHOOK")).isEqualTo("SKIPPED_OPT_OUT");
        assertThat(countWithId("SELECT count(*) FROM outbox o JOIN deliveries d ON d.id = o.delivery_id "
                + "WHERE d.notification_id = :id", id)).isZero();
        assertThat(jdbc.sql("SELECT overall_status FROM notifications WHERE id = :id")
                .param("id", id).query(String.class).single()).isEqualTo("COMPLETED");
    }

    @Test
    void recipientsWithoutOptOutsAreUnaffected() throws Exception {
        IssuedKey client = newClient();

        UUID id = create(client, "user-regular", "opt-3");

        assertThat(stateOf(id, "EMAIL")).isEqualTo("PENDING");
        assertThat(stateOf(id, "WEBHOOK")).isEqualTo("PENDING");
    }
}