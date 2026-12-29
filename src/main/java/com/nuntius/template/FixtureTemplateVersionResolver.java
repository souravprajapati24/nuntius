package com.nuntius.template;


import java.util.UUID;

import com.nuntius.platform.domain.Channel;
import org.springframework.stereotype.Component;

@Component
public class FixtureTemplateVersionResolver implements TemplateVersionResolver {

    @Override
    public int resolveLatestVersion(UUID clientId, String templateId, Channel channel) {
        return 1;
    }
}