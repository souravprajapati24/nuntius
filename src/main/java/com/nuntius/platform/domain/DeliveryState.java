package com.nuntius.platform.domain;

public enum DeliveryState {
    PENDING(false),
    PROCESSING(false),
    RETRY_SCHEDULED(false),
    PROVIDER_ACCEPTED(true),
    FAILED(true),
    DEAD_LETTERED(true),
    SKIPPED_OPT_OUT(true);

    private final boolean terminal;

    DeliveryState(boolean terminal) {
        this.terminal = terminal;
    }

    public boolean isTerminal() {
        return terminal;
    }
}