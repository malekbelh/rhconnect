package com.rhconnect.security;

import io.jsonwebtoken.Claims;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CurrentUserService {

    public static String getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof String) {
            return (String) principal;
        }
        return null;
    }

    public static Optional<String> getCurrentUserIdSafe() {
        return Optional.ofNullable(getCurrentUserId());
    }

    public static Claims getCurrentClaims() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object details = authentication.getDetails();
        if (details instanceof Claims) {
            return (Claims) details;
        }
        return null;
    }

    public static String getCurrentUserEmail() {
        Claims claims = getCurrentClaims();
        if (claims != null) {
            return claims.get("email", String.class);
        }
        return null;
    }

    /** Administrateur réel si la requête est faite en impersonation, sinon null. */
    public static String getImpersonatorId() {
        Claims claims = getCurrentClaims();
        return claims != null ? claims.get(JwtService.IMPERSONATOR_ID, String.class) : null;
    }

    public static String getImpersonatorEmail() {
        Claims claims = getCurrentClaims();
        return claims != null ? claims.get(JwtService.IMPERSONATOR_EMAIL, String.class) : null;
    }

    public static boolean hasRole(com.rhconnect.model.enums.Role role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role.name()));
    }

    public static boolean isAuthenticated() {
        return getCurrentUserId() != null;
    }
}
