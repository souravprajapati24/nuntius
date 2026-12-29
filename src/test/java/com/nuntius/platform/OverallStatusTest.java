package com.nuntius.platform;

import static com.nuntius.platform.domain.DeliveryState.*;
import static org.assertj.core.api.Assertions.assertThat;


import java.util.List;
import java.util.stream.Stream;

import com.nuntius.platform.domain.DeliveryState;
import com.nuntius.platform.domain.OverallStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class OverallStatusTest {

    static Stream<Arguments> cases() {
        return Stream.of(
                Arguments.of(List.of(PENDING), OverallStatus.ACCEPTED),
                Arguments.of(List.of(PROVIDER_ACCEPTED, PROCESSING), OverallStatus.ACCEPTED),
                Arguments.of(List.of(FAILED, RETRY_SCHEDULED), OverallStatus.ACCEPTED),
                Arguments.of(List.of(PROVIDER_ACCEPTED, PROVIDER_ACCEPTED), OverallStatus.COMPLETED),
                Arguments.of(List.of(SKIPPED_OPT_OUT, PROVIDER_ACCEPTED), OverallStatus.COMPLETED),
                Arguments.of(List.of(SKIPPED_OPT_OUT, SKIPPED_OPT_OUT), OverallStatus.COMPLETED),
                Arguments.of(List.of(PROVIDER_ACCEPTED, FAILED), OverallStatus.PARTIALLY_COMPLETED),
                Arguments.of(List.of(PROVIDER_ACCEPTED, DEAD_LETTERED), OverallStatus.PARTIALLY_COMPLETED),
                Arguments.of(List.of(FAILED, DEAD_LETTERED), OverallStatus.FAILED),
                Arguments.of(List.of(SKIPPED_OPT_OUT, FAILED), OverallStatus.FAILED));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void appliesTheOrderedRules(List<DeliveryState> states, OverallStatus expected) {
        assertThat(OverallStatus.compute(states)).isEqualTo(expected);
    }
}