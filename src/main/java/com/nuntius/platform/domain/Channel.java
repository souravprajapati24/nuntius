package com.nuntius.platform.domain;

public enum Channel {
    EMAIL,
    WEBHOOK;

    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (Channel channel : values()) {
            if (channel.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}