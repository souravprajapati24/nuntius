package com.nuntius.auth;

import java.util.UUID;

public record ApiPrincipal(UUID keyId, UUID clientId, Role role, String keyPrefix) {
}