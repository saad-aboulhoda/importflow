package dev.importflow;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest(properties = {"importflow.worker-enabled=false", "importflow.batch-size=2",
        "importflow.max-attempts=3", "importflow.lease-duration=30s"})
@AutoConfigureMockMvc
public abstract class PostgresIntegrationTest {
    private static final PostgreSQLContainer<?> POSTGRES;
    private static final String URL = System.getenv("TEST_DATABASE_URL");
    static {
        if (URL == null || URL.isBlank()) {
            POSTGRES = new PostgreSQLContainer<>("postgres:17.6")
                    .withDatabaseName("importflow_test");
            POSTGRES.start();
        } else {
            if (!URL.matches("jdbc:postgresql://[^/]+/importflow_test(?:\\?.*)?")) {
                throw new IllegalStateException("TEST_DATABASE_URL must name a dedicated importflow_test database; tests clear its data");
            }
            POSTGRES = null;
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> POSTGRES == null ? URL : POSTGRES.getJdbcUrl());
        registry.add("spring.datasource.username", () -> POSTGRES == null
                ? System.getenv().getOrDefault("TEST_DATABASE_USER", "importflow") : POSTGRES.getUsername());
        registry.add("spring.datasource.password", () -> POSTGRES == null
                ? System.getenv().getOrDefault("TEST_DATABASE_PASSWORD", "") : POSTGRES.getPassword());
        registry.add("importflow.storage-directory", () -> "target/test-uploads");
    }

    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected MockMvc mvc;

    @BeforeEach
    void clearDatabase() {
        jdbc.execute("TRUNCATE import_errors, import_jobs, products, users RESTART IDENTITY CASCADE");
    }
}
