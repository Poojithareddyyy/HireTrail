package com.hiretrail.controller.rest;

import com.hiretrail.dto.*;
import com.hiretrail.security.*;
import com.hiretrail.service.Accounts;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthApi {
    private final Accounts accounts;
    private final AuthenticationManager manager;
    private final TokenService tokens;

    public AuthApi(Accounts accounts, AuthenticationManager manager, TokenService tokens) {
        this.accounts = accounts;
        this.manager = manager;
        this.tokens = tokens;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    Views.User register(@Valid @RequestBody Inputs.Registration form) { return accounts.register(form); }

    @PostMapping("/auth/login")
    ResponseEntity<Views.Token> login(@Valid @RequestBody Inputs.Login form) {
        Authentication auth = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(form.email(), form.password()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens.issue(Identity.id(auth)));
    }

    @GetMapping("/me")
    Views.User me(Authentication auth) { return accounts.get(Identity.id(auth)); }

    @PatchMapping("/me/preferences")
    Views.User preferences(Authentication auth, @Valid @RequestBody Inputs.Preferences form) {
        return accounts.preferences(Identity.id(auth), form);
    }
}
