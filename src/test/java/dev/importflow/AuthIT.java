package dev.importflow;

import dev.importflow.auth.DevelopmentAccounts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthIT extends PostgresIntegrationTest {
    @Autowired PasswordEncoder encoder;
    @Autowired ApplicationContext context;
    @Test void defaultProfileDoesNotSeedDevelopmentAccounts() {
        assertThat(context.getBeansOfType(DevelopmentAccounts.class)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isZero();
    }
    @Test void loginVerifiesTheHashedPasswordAndLogoutRequiresCsrf() throws Exception {
        String hash = encoder.encode("test-password");
        jdbc.update("INSERT INTO users(username,password_hash) VALUES (?,?)", "alice", hash);
        assertThat(hash).doesNotContain("test-password");
        assertThat(encoder.matches("test-password", hash)).isTrue();
        var result = mvc.perform(formLogin().user("alice").password("test-password"))
                .andExpect(authenticated().withUsername("alice")).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) result.getRequest().getSession(false);
        mvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(formLogin().user("alice").password("wrong")).andExpect(unauthenticated());
    }
    @Test void apiErrorsAreJsonAndLoginPageContainsCsrf() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(post("/api/imports")).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("_csrf")));
    }
    @Test void developmentSeedIsIdempotentAndDoesNotResetExistingPasswords() throws Exception {
        var environment = new org.springframework.mock.env.MockEnvironment()
                .withProperty("DEV_ALICE_PASSWORD","first-alice-password").withProperty("DEV_BOB_PASSWORD","first-bob-password");
        var seed = new DevelopmentAccounts(org.springframework.jdbc.core.simple.JdbcClient.create(jdbc),encoder,environment);
        seed.run(new org.springframework.boot.DefaultApplicationArguments());
        String original = jdbc.queryForObject("SELECT password_hash FROM users WHERE username='alice'",String.class);
        environment.setProperty("DEV_ALICE_PASSWORD","replacement-password");
        seed.run(new org.springframework.boot.DefaultApplicationArguments());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users",Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM users WHERE username='alice'",String.class)).isEqualTo(original);
        assertThat(encoder.matches("first-alice-password",original)).isTrue();
    }
}
