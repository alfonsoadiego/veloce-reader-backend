package com.veloce.reader.util;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Utility class for extracting security context information.
 */
public final class SecurityUtils {

    private SecurityUtils() {
        // Utility class
    }

    /**
     * Extracts the current user ID (subject claim) from the JWT in the SecurityContext.
     *
     * @return The user ID from the JWT "sub" claim
     * @throws IllegalStateException if no authenticated principal is found
     */
    public static String getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalStateException("No authenticated user found in security context");
        }
        return jwt.getSubject();
    }
}
