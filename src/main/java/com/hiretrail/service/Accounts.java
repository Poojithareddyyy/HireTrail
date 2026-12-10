package com.hiretrail.service;

import com.hiretrail.dto.Inputs;
import com.hiretrail.dto.Views;
import com.hiretrail.entity.Account;
import com.hiretrail.exception.Problem;
import com.hiretrail.repository.AccountRepository;
import com.hiretrail.security.AccountPrincipal;
import com.hiretrail.util.Text;
import java.nio.charset.StandardCharsets;
import java.time.*;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Accounts implements UserDetailsService {
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;

    public Accounts(AccountRepository accounts, PasswordEncoder encoder) {
        this.accounts = accounts;
        this.encoder = encoder;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        Account user = accounts.findByEmail(Text.email(username))
            .orElseThrow(() -> new UsernameNotFoundException("Account could not be found."));
        return new AccountPrincipal(user.id, user.email, user.passwordHash);
    }

    @Transactional
    public Views.User register(Inputs.Registration data) {
        String email = Text.email(data.email());
        if (accounts.existsByEmail(email)) throw Problem.conflict("An account already uses this email.");
        if (data.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw Problem.field("password", "Use a password with at most 72 UTF-8 bytes.");
        }
        Account user = new Account();
        user.name = data.name().strip();
        user.email = email;
        user.passwordHash = encoder.encode(data.password());
        user.createdAt = Instant.now();
        return view(accounts.saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public Views.User get(long id) {
        return view(accounts.findById(id).orElseThrow(Problem::missing));
    }

    @Transactional
    public Views.User preferences(long id, Inputs.Preferences data) {
        Account user = accounts.lockById(id).orElseThrow(Problem::missing);
        if (data.name() != null) {
            if (data.name().isBlank()) throw Problem.field("name", "Enter your name.");
            user.name = data.name().strip();
        }
        if (data.timezone() != null) {
            try {
                user.timezone = ZoneId.of(data.timezone().strip()).getId();
            } catch (DateTimeException ex) {
                throw Problem.field("timezone", "Enter a valid time zone, such as UTC or Asia/Kolkata.");
            }
        }
        if (data.weeklyGoal() != null) user.weeklyGoal = data.weeklyGoal() == 0 ? null : data.weeklyGoal();
        return view(user);
    }

    private Views.User view(Account user) {
        return new Views.User(user.id, user.name, user.email, user.timezone, user.weeklyGoal);
    }
}
