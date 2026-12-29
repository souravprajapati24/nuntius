package com.nuntius.template;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.nuntius.platform.domain.Channel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;


@Component
public class FixtureOptOutLookup implements OptOutLookup {

    private final Map<String, Set<Channel>> optedOut;

    public FixtureOptOutLookup(@Value("${app.fixtures.opted-out:}") String raw) {
        Map<String, Set<Channel>> parsed = new HashMap<>();
        for (String entry : raw.split(",")) {
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int separator = trimmed.lastIndexOf(':');
            if (separator <= 0 || separator == trimmed.length() - 1) {
                throw new IllegalArgumentException(
                        "Invalid app.fixtures.opted-out entry '" + trimmed + "'; expected recipientId:CHANNEL");
            }
            String recipient = trimmed.substring(0, separator);
            Channel channel = Channel.valueOf(trimmed.substring(separator + 1).trim().toUpperCase(Locale.ROOT));
            parsed.computeIfAbsent(recipient, key -> EnumSet.noneOf(Channel.class)).add(channel);
        }
        this.optedOut = parsed;
    }

    @Override
    public Set<Channel> optedOutChannels(UUID clientId, String recipientId, Set<Channel> requested) {
        Set<Channel> result = EnumSet.noneOf(Channel.class);
        Set<Channel> configured = optedOut.get(recipientId);
        if (configured != null) {
            for (Channel channel : requested) {
                if (configured.contains(channel)) {
                    result.add(channel);
                }
            }
        }
        return result;
    }
}
