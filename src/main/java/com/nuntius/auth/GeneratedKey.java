package com.nuntius.auth;

import com.nuntius.platform.Hashing;

public record GeneratedKey(String prefix, String secret) {

    public String fullKey() {
        return prefix + "." + secret;
    }

    public String secretHash() {
        return Hashing.sha256Hex(secret);
    }

    @Override
    public String toString() {
        return "GeneratedKey[prefix=" + prefix + "]";
    }
}
