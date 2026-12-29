package com.nuntius.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import com.nuntius.platform.error.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ApiKeyAuthenticatorTest {

    private final ApiKeyRepository repository = mock(ApiKeyRepository.class);
    private final ApiKeyAuthenticator authenticator = new ApiKeyAuthenticator(repository);
    private final KeyGenerator generator = new KeyGenerator();

    private ApiKeyRecord record(GeneratedKey key, Role role, String status) {
        UUID clientId = role == Role.CLIENT ? UUID.randomUUID() : null;
        return new ApiKeyRecord(UUID.randomUUID(), clientId, role, key.secretHash(), status);
    }

    @Test
    void validActiveKeyAuthenticates() {
        GeneratedKey key = generator.generate();
        ApiKeyRecord stored = record(key, Role.CLIENT, "ACTIVE");
        when(repository.findByPrefix(key.prefix())).thenReturn(Optional.of(stored));

        ApiPrincipal principal = authenticator.authenticate("Bearer " + key.fullKey());

        assertThat(principal.keyId()).isEqualTo(stored.id());
        assertThat(principal.clientId()).isEqualTo(stored.clientId());
        assertThat(principal.role()).isEqualTo(Role.CLIENT);
        assertThat(principal.keyPrefix()).isEqualTo(key.prefix());
    }

    @Test
    void schemeIsCaseInsensitive() {
        GeneratedKey key = generator.generate();
        when(repository.findByPrefix(key.prefix())).thenReturn(Optional.of(record(key, Role.OPERATOR, "ACTIVE")));

        ApiPrincipal principal = authenticator.authenticate("bearer " + key.fullKey());

        assertThat(principal.role()).isEqualTo(Role.OPERATOR);
        assertThat(principal.clientId()).isNull();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "Bearer", "Bearer ", "Basic abc", "Bearer nodot", "Bearer short.secret",
            "Bearer abcdefgh.", "Bearer abcdefgh.secret"})
    void malformedOrUnknownCredentialsAreRejected(String header) {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> authenticator.authenticate(header))
                .satisfies(e -> assertThat(e.code()).isEqualTo("UNAUTHENTICATED"));
    }

    @Test
    void wrongSecretIsRejected() {
        GeneratedKey key = generator.generate();
        when(repository.findByPrefix(key.prefix())).thenReturn(Optional.of(record(key, Role.CLIENT, "ACTIVE")));

        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> authenticator.authenticate("Bearer " + key.prefix() + ".not-the-secret"))
                .satisfies(e -> assertThat(e.status().value()).isEqualTo(401));
    }

    @Test
    void revokedKeyIsRejected() {
        GeneratedKey key = generator.generate();
        when(repository.findByPrefix(key.prefix())).thenReturn(Optional.of(record(key, Role.CLIENT, "REVOKED")));

        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> authenticator.authenticate("Bearer " + key.fullKey()))
                .satisfies(e -> assertThat(e.status().value()).isEqualTo(401));
    }

    @Test
    void generatedKeysHaveThePrefixSecretFormatAndNeverPrintTheSecret() {
        GeneratedKey key = generator.generate();

        assertThat(key.prefix()).matches("[A-Za-z0-9]{8}");
        assertThat(key.secret()).matches("[A-Za-z0-9_-]{43}");
        assertThat(key.fullKey()).isEqualTo(key.prefix() + "." + key.secret());
        assertThat(key.secretHash()).matches("[0-9a-f]{64}");
        assertThat(key.toString()).doesNotContain(key.secret());
        assertThat(generator.generate().fullKey()).isNotEqualTo(key.fullKey());
    }
}