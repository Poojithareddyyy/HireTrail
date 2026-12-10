package com.hiretrail.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class Identity {
    private Identity() {}

    public static long id(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwt) return Long.parseLong(jwt.getToken().getSubject());
        return ((AccountPrincipal) auth.getPrincipal()).id();
    }
}
