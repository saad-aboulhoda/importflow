package dev.importflow;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FoundationIT extends PostgresIntegrationTest {
    @Test
    void healthIsPublicAndReportsDatabaseAvailability() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void migrationsCreateTablesAndEnforceProductConstraints() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success", Integer.class)).isEqualTo(1);
        Long owner = jdbc.queryForObject("INSERT INTO users(username,password_hash) VALUES ('test','hash') RETURNING id", Long.class);
        jdbc.update("INSERT INTO products(user_id,sku,name,price,stock) VALUES (?,?,?,?,?)", owner, "SKU-1", "Keyboard", new BigDecimal("499.90"), 25);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO products(user_id,sku,name,price,stock) VALUES (?,?,?,?,?)", owner, "SKU-1", "Duplicate", BigDecimal.ONE, 1))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO products(user_id,sku,name,price,stock) VALUES (?,?,?,?,?)", owner, "SKU-2", "Invalid", new BigDecimal("-1"), 1))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT price FROM products", BigDecimal.class)).isEqualByComparingTo("499.90");
    }
}
