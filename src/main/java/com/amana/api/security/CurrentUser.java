package com.amana.api.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.amana.api.user.Role;

/**
 * Who is calling. The JWT subject is the user id. The role comes from the database on every request
 * (see SecurityConfig), so a role change or deactivation takes effect at once.
 */
@Component
public class CurrentUser {

    public Long id() {
        Long id = idOrNull();
        if (id == null) {
            throw new IllegalStateException("No signed-in user");
        }
        return id;
    }

    /** The caller's id, or null on a public endpoint called without a token. */
    public Long idOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            return Long.valueOf(jwt.getToken().getSubject());
        }
        return null;
    }

    /** Operators and managers: they can see and act on every employer's requests, trials and placements. */
    public boolean isStaff() {
        return has(Role.OPERATOR) || has(Role.MANAGER);
    }

    public boolean isManager() {
        return has(Role.MANAGER);
    }

    private boolean has(Role role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + role.name()).equals(a.getAuthority()));
    }
}
