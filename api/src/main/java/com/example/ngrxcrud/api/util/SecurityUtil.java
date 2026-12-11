package com.example.ngrxcrud.api.util;

import com.example.ngrxcrud.api.security.UserDetailsImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

/** Resolves the authenticated employee from the security context. */
public final class SecurityUtil {

    private SecurityUtil() {
    }

    public static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserDetailsImpl user) {
            return user.getId();
        }
        return null;
    }

    public static String currentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserDetailsImpl user) {
            return user.getEmail();
        }
        return null;
    }

    public static String currentUsername() {
        return currentUserEmail();
    }
}