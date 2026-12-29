package com.nuntius.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.nuntius.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

class KeyAdminServiceIT extends AbstractIntegrationTest {

    private long keysWithStatus(UUID clientId, String status) {
        return jdbc.sql("SELECT count(*) FROM api_keys WHERE client_id = :id AND status = :status")
                .param("id", clientId)
                .param("status", status)
                .query(Long.class).single();
    }

    @Test
    void createClientIssuesOneActiveClientKey() {
        IssuedKey issued = newClient();

        assertThat(issued.role()).isEqualTo(Role.CLIENT);
        assertThat(issued.apiKey()).startsWith(issued.keyPrefix() + ".");
        assertThat(keysWithStatus(issued.clientId(), "ACTIVE")).isEqualTo(1);
    }

    @Test
    void creatingTheSameClientTwiceFails() {
        String name = "dup-" + UUID.randomUUID();
        keys.createClient(name);

        assertThatThrownBy(() -> keys.createClient(name))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void invalidClientNamesAreRejected() {
        assertThatThrownBy(() -> keys.createClient("bad;name")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> keys.createClient("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> keys.createClient(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rotationRevokesOldKeysAndIssuesOneNewActiveKey() {
        IssuedKey first = newClient();

        IssuedKey second = keys.rotateClientKey(first.clientName());
        IssuedKey third = keys.rotateClientKey(first.clientName());

        assertThat(second.keyPrefix()).isNotEqualTo(first.keyPrefix());
        assertThat(third.clientId()).isEqualTo(first.clientId());
        assertThat(keysWithStatus(first.clientId(), "ACTIVE")).isEqualTo(1);
        assertThat(keysWithStatus(first.clientId(), "REVOKED")).isEqualTo(2);
    }

    @Test
    void rotatingAnUnknownClientFails() {
        assertThatThrownBy(() -> keys.rotateClientKey("unknown-" + UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not exist");
    }

    @Test
    void operatorKeyHasNoClientAndOnlyOneActiveKeyExists() {
        IssuedKey operator = keys.rotateOperatorKey();

        assertThat(operator.role()).isEqualTo(Role.OPERATOR);
        assertThat(operator.clientId()).isNull();
        assertThatThrownBy(() -> keys.createOperatorKey())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("rotate-operator");

        IssuedKey rotated = keys.rotateOperatorKey();
        Long active = jdbc.sql("SELECT count(*) FROM api_keys WHERE role = 'OPERATOR' AND status = 'ACTIVE'")
                .query(Long.class).single();
        assertThat(rotated.keyPrefix()).isNotEqualTo(operator.keyPrefix());
        assertThat(active).isEqualTo(1);
    }
}