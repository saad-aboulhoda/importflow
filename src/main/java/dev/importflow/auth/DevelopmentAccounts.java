package dev.importflow.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class DevelopmentAccounts implements ApplicationRunner {
    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final Environment environment;
    public DevelopmentAccounts(JdbcClient jdbc, PasswordEncoder encoder, Environment environment) {
        this.jdbc = jdbc; this.encoder = encoder; this.environment = environment;
    }
    @Override public void run(ApplicationArguments args) {
        seed("alice", environment.getProperty("DEV_ALICE_PASSWORD", "alice-local-only"));
        seed("bob", environment.getProperty("DEV_BOB_PASSWORD", "bob-local-only"));
    }
    private void seed(String username, String password) {
        jdbc.sql("INSERT INTO users(username,password_hash) VALUES (:name,:hash) ON CONFLICT (username) DO NOTHING")
                .param("name", username).param("hash", encoder.encode(password)).update();
    }
}
