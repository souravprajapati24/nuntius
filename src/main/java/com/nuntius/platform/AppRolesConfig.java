package com.nuntius.platform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppRolesConfig {

    private static final Logger log = LoggerFactory.getLogger(AppRolesConfig.class);

    @Bean
    public AppRoles appRoles(@Value("${app.roles:}") String raw) {
        AppRoles roles = AppRoles.parse(raw);
        log.info("Active application roles: {}", roles);
        return roles;
    }
}