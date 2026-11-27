package io.github.hberg1.supportticketing.common;

import io.github.hberg1.supportticketing.user.Role;
import org.springframework.security.oauth2.jwt.Jwt;

/** Utilisateur authentifié, lu dans le JWT (identifiant et rôle). */
public record AuthUser(Long id, Role role) {

    public static final String ROLE_CLAIM = "role";

    public static AuthUser from(Jwt jwt) {
        return new AuthUser(Long.valueOf(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString(ROLE_CLAIM)));
    }

    public boolean isStaff() {
        return role == Role.AGENT || role == Role.ADMIN;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
