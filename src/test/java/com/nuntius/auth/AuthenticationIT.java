package com.nuntius.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.nuntius.platform.Hashing;
import com.nuntius.support.AbstractIntegrationTest;
import com.nuntius.support.TestBodies;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AuthenticationIT extends AbstractIntegrationTest {

    @Test
    void missingKeyReturns401AndCreatesNoRecords() throws Exception {
        long notificationsBefore = countAll("notifications");
        long deliveriesBefore = countAll("deliveries");
        long outboxBefore = countAll("outbox");

        postNotification(null, "k-missing", TestBodies.valid().toString())
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        assertThat(countAll("notifications")).isEqualTo(notificationsBefore);
        assertThat(countAll("deliveries")).isEqualTo(deliveriesBefore);
        assertThat(countAll("outbox")).isEqualTo(outboxBefore);
    }

    @Test
    void everyAuthenticationFailureReturnsTheSameBody() throws Exception {
        IssuedKey original = newClient();
        IssuedKey rotated = keys.rotateClientKey(original.clientName());

        List<String> headers = Arrays.asList(
                null,
                "",
                "Bearer",
                "Bearer ",
                "Basic abc",
                "Bearer nodot",
                "Bearer ZZZZZZZZ.abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG",
                "Bearer " + rotated.keyPrefix() + ".wrong-secret",
                "Bearer " + original.apiKey());

        Set<String> bodies = new HashSet<>();
        for (String header : headers) {
            MockHttpServletRequestBuilder request = post("/api/v1/notifications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Idempotency-Key", "k-uniform")
                    .content(TestBodies.valid().toString());
            if (header != null) {
                request.header("Authorization", header);
            }
            MvcResult result = mvc.perform(request).andExpect(status().isUnauthorized()).andReturn();
            bodies.add(result.getResponse().getContentAsString());
        }

        assertThat(bodies).hasSize(1);
    }

    @Test
    void operatorKeyOnClientEndpointReturns403() throws Exception {
        IssuedKey operator = newOperatorKey();

        postNotification(operator.apiKey(), "k-op", TestBodies.valid().toString())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void clientKeyOnOperatorEndpointReturns403() throws Exception {
        IssuedKey client = newClient();

        mvc.perform(get("/api/v1/admin/_probe").header("Authorization", "Bearer " + client.apiKey()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void operatorKeyOnOperatorEndpointIsAllowed() throws Exception {
        IssuedKey operator = newOperatorKey();

        mvc.perform(get("/api/v1/admin/_probe").header("Authorization", "Bearer " + operator.apiKey()))
                .andExpect(status().isOk());
    }

    @Test
    void operatorEndpointWithoutKeyReturns401() throws Exception {
        mvc.perform(get("/api/v1/admin/_probe")).andExpect(status().isUnauthorized());
    }

    @Test
    void rotationRevokesTheOldKeyImmediatelyAndTheClientKeepsItsData() throws Exception {
        IssuedKey first = newClient();
        UUID notificationId = createNotification(first.apiKey(), "rot-1");

        IssuedKey second = keys.rotateClientKey(first.clientName());

        getNotification(first.apiKey(), notificationId.toString()).andExpect(status().isUnauthorized());
        getNotification(second.apiKey(), notificationId.toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationId").value(notificationId.toString()));
        assertThat(second.clientId()).isEqualTo(first.clientId());
    }
    @Test
    void onlyTheHashOfTheSecretIsStored() {
        IssuedKey client = newClient();
        String secret = client.apiKey().substring(client.apiKey().indexOf('.') + 1);

        String storedHash = jdbc.sql("SELECT key_hash FROM api_keys WHERE key_prefix = :prefix")
                .param("prefix", client.keyPrefix())
                .query(String.class).single();
        Long plaintextMatches = jdbc.sql("SELECT count(*) FROM api_keys WHERE key_hash = :secret OR key_prefix = :secret")
                .param("secret", secret)
                .query(Long.class).single();

        assertThat(storedHash).isEqualTo(Hashing.sha256Hex(secret)).hasSize(64).doesNotContain(secret);
        assertThat(plaintextMatches).isZero();
    }
}
