package com.nuntius.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.nuntius.auth.IssuedKey;
import com.nuntius.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

class GetNotificationIT extends AbstractIntegrationTest {

    @Test
    void returnsOverallStatusAndPerChannelState() throws Exception {
        IssuedKey client = newClient();
        UUID id = createNotification(client.apiKey(), "get-1");

        getNotification(client.apiKey(), id.toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationId").value(id.toString()))
                .andExpect(jsonPath("$.eventId").value("order-123"))
                .andExpect(jsonPath("$.eventType").value("ORDER_CONFIRMED"))
                .andExpect(jsonPath("$.recipientId").value("user-456"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.overallStatus").value("ACCEPTED"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.deliveries", hasSize(2)))
                .andExpect(jsonPath("$.deliveries[0].channel").value("EMAIL"))
                .andExpect(jsonPath("$.deliveries[0].state").value("PENDING"))
                .andExpect(jsonPath("$.deliveries[0].attemptCount").value(0))
                .andExpect(jsonPath("$.deliveries[0].templateVersion").value(1))
                .andExpect(jsonPath("$.deliveries[0].attempts").isEmpty())
                .andExpect(jsonPath("$.deliveries[1].channel").value("WEBHOOK"))
                .andExpect(jsonPath("$.deliveries[1].state").value("PENDING"));
    }

    @Test
    void returnsRecordedAttemptsWithTheirDetails() throws Exception {
        IssuedKey client = newClient();
        UUID id = createNotification(client.apiKey(), "get-attempts");
        UUID emailDelivery = jdbc.sql("SELECT id FROM deliveries WHERE notification_id = :id AND channel = 'EMAIL'")
                .param("id", id)
                .query((rs, rowNum) -> rs.getObject("id", UUID.class))
                .single();
        jdbc.sql("""
                        INSERT INTO delivery_attempts (id, delivery_id, attempt_no, started_at, finished_at,
                            outcome, provider_status, provider_response, latency_ms, worker_id)
                        VALUES (:attemptId, :deliveryId, 1, now(), now(), 'PROVIDER_ACCEPTED', '250', '2.0.0 OK', 94, 'test-worker')
                        """)
                .param("attemptId", UUID.randomUUID())
                .param("deliveryId", emailDelivery)
                .update();

        getNotification(client.apiKey(), id.toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveries[0].attempts", hasSize(1)))
                .andExpect(jsonPath("$.deliveries[0].attempts[0].attemptNo").value(1))
                .andExpect(jsonPath("$.deliveries[0].attempts[0].outcome").value("PROVIDER_ACCEPTED"))
                .andExpect(jsonPath("$.deliveries[0].attempts[0].providerStatus").value("250"))
                .andExpect(jsonPath("$.deliveries[0].attempts[0].providerResponse").value("2.0.0 OK"))
                .andExpect(jsonPath("$.deliveries[0].attempts[0].latencyMs").value(94))
                .andExpect(jsonPath("$.deliveries[0].attempts[0].startedAt").isNotEmpty())
                .andExpect(jsonPath("$.deliveries[0].attempts[0].finishedAt").isNotEmpty())
                .andExpect(jsonPath("$.deliveries[1].attempts").isEmpty());
    }

    @Test
    void anotherClientsNotificationReturns404() throws Exception {
        IssuedKey owner = newClient();
        IssuedKey other = newClient();
        UUID id = createNotification(owner.apiKey(), "get-owner");

        getNotification(other.apiKey(), id.toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void unknownAndMalformedIdsReturn404() throws Exception {
        IssuedKey client = newClient();

        getNotification(client.apiKey(), UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        getNotification(client.apiKey(), "not-a-uuid")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void requiresAClientKey() throws Exception {
        IssuedKey client = newClient();
        UUID id = createNotification(client.apiKey(), "get-auth");
        IssuedKey operator = newOperatorKey();

        getNotification(null, id.toString()).andExpect(status().isUnauthorized());
        getNotification(operator.apiKey(), id.toString()).andExpect(status().isForbidden());
        assertThat(countAll("notifications")).isGreaterThanOrEqualTo(1);
    }
}