package com.nuntius.auth;

import java.util.UUID;

public record IssuedKey(Role role, UUID clientId, String clientName, String keyPrefix, String apiKey) {

    @Override
    public String toString() {
        return "IssuedKey[role=" + role + ", clientName=" + clientName + ", keyPrefix=" + keyPrefix + "]";
    }
}