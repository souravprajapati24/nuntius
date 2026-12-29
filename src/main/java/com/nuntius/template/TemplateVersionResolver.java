package com.nuntius.template;

import com.nuntius.platform.domain.Channel;

import java.util.UUID;

public interface TemplateVersionResolver {

    int resolveLatestVersion(UUID clientId, String templateId, Channel channel);
}
