package com.nuntius.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.nuntius.auth.IssuedKey;
import com.nuntius.auth.KeyAdminService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "APP_ROLES=api,worker,poller,sweeper,detector",
        "DB_POOL_SIZE=5","SERVER_PORT=8082"
})
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("management.server.port", () -> "-1");
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected KeyAdminService keys;

    @Autowired
    protected ObjectMapper mapper;

    protected IssuedKey newClient() {
        return keys.createClient("client-" + UUID.randomUUID());
    }

    protected IssuedKey newOperatorKey() {
        return keys.rotateOperatorKey();
    }

    protected ResultActions postNotification(String apiKey, String idempotencyKey, String body) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/notifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (apiKey != null) {
            request.header("Authorization", "Bearer " + apiKey);
        }
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(request);
    }

    protected ResultActions getNotification(String apiKey, String id) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/v1/notifications/" + id);
        if (apiKey != null) {
            request.header("Authorization", "Bearer " + apiKey);
        }
        return mvc.perform(request);
    }


    protected UUID createNotification(String apiKey, String idempotencyKey) throws Exception {
        String body = postNotification(apiKey, idempotencyKey, TestBodies.valid().toString())
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.notificationId");
        return UUID.fromString(id);
    }

    protected long countAll(String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
    }

    protected long countWithId(String sql, UUID id) {
        return jdbc.sql(sql).param("id", id).query(Long.class).single();
    }

    protected long notificationsOf(UUID clientId) {
        return countWithId("SELECT count(*) FROM notifications WHERE client_id = :id", clientId);
    }
}
