package dev.importflow.auth;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AccountService implements UserDetailsService {
    private final JdbcClient jdbc;
    public AccountService(JdbcClient jdbc) { this.jdbc = jdbc; }
    @Override public Account loadUserByUsername(String username) {
        return jdbc.sql("SELECT id, username, password_hash FROM users WHERE username = :username")
                .param("username", username)
                .query((rs, row) -> new Account(rs.getLong("id"), rs.getString("username"), rs.getString("password_hash")))
                .optional().orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }
}
