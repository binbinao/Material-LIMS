package com.lims.service.security;

import com.lims.common.security.JwtTokenProvider;
import com.lims.common.security.SecurityUtils;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Explicit Data permission scope passed to {@link ScopedQueryService}.
 * It carries identity and roles so the authorization rule is visible at
 * the interface instead of being read from the SecurityContext by a SQL
 * parser.
 */
public record DataPermissionScope(String userId, Set<String> roles) {

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MANAGER = "MANAGER";

    public DataPermissionScope {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /** Scope of the caller associated with the current SecurityContext. */
    public static DataPermissionScope current() {
        JwtTokenProvider.AuthPrincipal principal = SecurityUtils.getCurrentPrincipal();
        if (principal != null) {
            return from(principal);
        }
        return new DataPermissionScope(SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentRoles().stream()
                        .map(role -> role.toUpperCase(Locale.ROOT))
                        .collect(Collectors.toSet()));
    }

    public static DataPermissionScope from(JwtTokenProvider.AuthPrincipal principal) {
        if (principal == null) {
            return new DataPermissionScope(null, Set.of());
        }
        Set<String> roles = Arrays.stream(principal.roles() == null ? new String[0] : principal.roles().split(","))
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .map(role -> role.toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return new DataPermissionScope(principal.userId(), roles);
    }

    /** MANAGER / ADMIN keep full visibility, as in the legacy interceptor. */
    public boolean privileged() {
        return roles.contains(ROLE_ADMIN) || roles.contains(ROLE_MANAGER);
    }
}
