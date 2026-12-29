package com.nuntius.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AppRolesTest {

    @Test
    void parsesCommaSeparatedRolesIgnoringCaseAndSpaces() {
        AppRoles roles = AppRoles.parse(" api , Worker,POLLER ");

        assertThat(roles.has(AppRole.API)).isTrue();
        assertThat(roles.has(AppRole.WORKER)).isTrue();
        assertThat(roles.has(AppRole.POLLER)).isTrue();
        assertThat(roles.has(AppRole.SWEEPER)).isFalse();
        assertThat(roles.has(AppRole.DETECTOR)).isFalse();
    }

    @Test
    void blankNullAndNoneGiveNoRoles() {
        assertThat(AppRoles.parse("").asSet()).isEmpty();
        assertThat(AppRoles.parse(null).asSet()).isEmpty();
        assertThat(AppRoles.parse("none").asSet()).isEmpty();
    }

    @Test
    void unknownRoleFailsFast() {
        assertThatThrownBy(() -> AppRoles.parse("api,queue"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("queue");
    }
}