package com.nuntius.platform.domain;

public enum Priority {
    CRITICAL(0),
    HIGH(1),
    NORMAL(2),
    LOW(3);

    private final int rank;

    Priority(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (Priority priority : values()) {
            if (priority.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}