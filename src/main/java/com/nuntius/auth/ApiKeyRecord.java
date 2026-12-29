package com.nuntius.auth;

import java.util.UUID;

public record ApiKeyRecord(UUID id, UUID clientId, Role role, String keyHash, String status) {
}