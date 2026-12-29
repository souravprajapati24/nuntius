package com.nuntius.platform.domain;

import java.util.Collection;

public enum OverallStatus {
    ACCEPTED,
    COMPLETED,
    PARTIALLY_COMPLETED,
    FAILED;

    public static OverallStatus compute(Collection<DeliveryState> states) {
        boolean anyOpen = states.stream().anyMatch(state -> !state.isTerminal());
        if (anyOpen) {
            return ACCEPTED;
        }
        boolean allSucceededOrSkipped = states.stream().allMatch(
                state -> state == DeliveryState.PROVIDER_ACCEPTED || state == DeliveryState.SKIPPED_OPT_OUT);
        if (allSucceededOrSkipped) {
            return COMPLETED;
        }
        boolean anyAccepted = states.stream().anyMatch(state -> state == DeliveryState.PROVIDER_ACCEPTED);
        if (anyAccepted) {
            return PARTIALLY_COMPLETED;
        }
        return FAILED;
    }
}