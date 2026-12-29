package com.nuntius.template;

import com.nuntius.platform.domain.Channel;

import java.util.Set;
import java.util.UUID;

public interface OptOutLookup {

    Set<Channel> optedOutChannels(UUID clientId, String recipientId, Set<Channel> requested);
}