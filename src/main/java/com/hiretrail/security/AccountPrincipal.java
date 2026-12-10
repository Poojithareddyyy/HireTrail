package com.hiretrail.security;

import org.springframework.security.core.userdetails.User;

public class AccountPrincipal extends User {
    private final long id;

    public AccountPrincipal(long id, String email, String passwordHash) {
        super(email, passwordHash, java.util.List.of());
        this.id = id;
    }

    public long id() { return id; }
}
