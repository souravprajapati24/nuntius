package com.nuntius.platform;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;


public final class AppRoles {

    private final Set<AppRole> roles;

    private AppRoles(Set<AppRole> roles) {
        this.roles = roles;
    }

    public static AppRoles parse(String raw) {
        EnumSet<AppRole> parsed = EnumSet.noneOf(AppRole.class);
        if (raw != null) {
            for (String token : raw.split(",")) {
                String name = token.trim();
                if (name.isEmpty() || name.equalsIgnoreCase("none")) {
                    continue;
                }
                try {
                    parsed.add(AppRole.valueOf(name.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Unknown application role '" + name + "' in app.roles", e);
                }
            }
        }
        return new AppRoles(parsed);
    }

    public boolean has(AppRole role) {
        return roles.contains(role);
    }

    public Set<AppRole> asSet() {
        return Collections.unmodifiableSet(roles);
    }

    @Override
    public String toString() {
        return roles.toString();
    }
}