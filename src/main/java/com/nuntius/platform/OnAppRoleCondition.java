package com.nuntius.platform;

import java.util.Map;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

public class OnAppRoleCondition implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Map<String, Object> attributes = metadata.getAnnotationAttributes(ConditionalOnAppRole.class.getName());
        if (attributes == null) {
            return true;
        }
        AppRole required = (AppRole) attributes.get("value");
        String raw = context.getEnvironment().getProperty("app.roles", "");
        return AppRoles.parse(raw).has(required);
    }
}