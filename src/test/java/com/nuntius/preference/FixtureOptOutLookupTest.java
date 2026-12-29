package com.nuntius.preference;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumSet;
import java.util.UUID;

import com.nuntius.platform.domain.Channel;
import com.nuntius.template.FixtureOptOutLookup;
import org.junit.jupiter.api.Test;

class FixtureOptOutLookupTest {

    private static final UUID CLIENT = UUID.randomUUID();

    @Test
    void emptyConfigurationOptsNobodyOut() {
        FixtureOptOutLookup lookup = new FixtureOptOutLookup("");

        assertThat(lookup.optedOutChannels(CLIENT, "u1", EnumSet.allOf(Channel.class))).isEmpty();
    }

    @Test
    void returnsOnlyRequestedChannelsTheRecipientOptedOutOf() {
        FixtureOptOutLookup lookup = new FixtureOptOutLookup("u1:EMAIL, u1:webhook ,u2:EMAIL");

        assertThat(lookup.optedOutChannels(CLIENT, "u1", EnumSet.of(Channel.EMAIL))).containsExactly(Channel.EMAIL);
        assertThat(lookup.optedOutChannels(CLIENT, "u1", EnumSet.allOf(Channel.class)))
                .containsExactlyInAnyOrder(Channel.EMAIL, Channel.WEBHOOK);
        assertThat(lookup.optedOutChannels(CLIENT, "u2", EnumSet.allOf(Channel.class))).containsExactly(Channel.EMAIL);
        assertThat(lookup.optedOutChannels(CLIENT, "u3", EnumSet.allOf(Channel.class))).isEmpty();
    }

    @Test
    void malformedEntriesFailFast() {
        assertThatThrownBy(() -> new FixtureOptOutLookup("no-separator"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FixtureOptOutLookup("u1:SMS"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}