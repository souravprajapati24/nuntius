package com.nuntius.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

import com.nuntius.platform.Hashing;
import com.nuntius.platform.error.ApiException;
import org.springframework.stereotype.Service;

@Service
public class ApiKeyAuthenticator {

    private static final String BEARER = "Bearer ";
    private static final int MAX_KEY_LENGTH = 128;
    private static final String DUMMY_HASH = "0".repeat(64);

    private final ApiKeyRepository repository;

    public ApiKeyAuthenticator(ApiKeyRepository repository) {
        this.repository = repository;
    }

    public ApiPrincipal authenticate(String authorizationHeader) {
        if (authorizationHeader == null
                || authorizationHeader.length() <= BEARER.length()
                || !authorizationHeader.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            throw ApiException.unauthenticated();
        }
        String token = authorizationHeader.substring(BEARER.length()).trim();
        int dot = token.indexOf('.');
        if (dot != KeyGenerator.PREFIX_LENGTH || dot == token.length() - 1 || token.length() > MAX_KEY_LENGTH) {
            throw ApiException.unauthenticated();
        }
        String prefix = token.substring(0, dot);
        String secret = token.substring(dot + 1);

        Optional<ApiKeyRecord> stored = repository.findByPrefix(prefix);
        String presentedHash = Hashing.sha256Hex(secret);
        String storedHash = stored.map(ApiKeyRecord::keyHash).orElse(DUMMY_HASH);
        boolean hashesMatch = MessageDigest.isEqual(
                presentedHash.getBytes(StandardCharsets.US_ASCII),
                storedHash.getBytes(StandardCharsets.US_ASCII));

        if (stored.isEmpty() || !hashesMatch || !"ACTIVE".equals(stored.get().status())) {
            throw ApiException.unauthenticated();
        }
        ApiKeyRecord record = stored.get();
        return new ApiPrincipal(record.id(), record.clientId(), record.role(), prefix);
    }
}