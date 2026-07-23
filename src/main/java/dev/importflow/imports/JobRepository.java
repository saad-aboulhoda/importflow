package dev.importflow.imports;

import dev.importflow.shared.ApiException;
import dev.importflow.shared.Page;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

@Repository
public class JobRepository {
    private final JdbcClient jdbc;
    private final ImportSettings settings;
    public JobRepository(JdbcClient jdbc, ImportSettings settings) { this.jdbc = jdbc; this.settings = settings; }
    public UUID create(long owner, String filename, String storageKey) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO import_jobs(id,user_id,original_filename,storage_key) VALUES (:id,:owner,:filename,:storage)")
                .param("id", id).param("owner", owner).param("filename", filename).param("storage", storageKey).update();
        return id;
    }
    public ImportJob findOwned(long owner, UUID id) {
        return jdbc.sql("SELECT * FROM import_jobs WHERE id=:id AND user_id=:owner").param("id", id).param("owner", owner)
                .query(mapper()).optional().orElseThrow(ApiException::notFound);
    }
    public Page<ImportJob> findOwned(long owner, int page, int size) {
        long offset = Page.offset(page, size);
        var items = jdbc.sql("SELECT * FROM import_jobs WHERE user_id=:owner ORDER BY created_at DESC,id DESC LIMIT :size OFFSET :offset")
                .param("owner", owner).param("size", size).param("offset", offset).query(mapper()).list();
        long total = jdbc.sql("SELECT count(*) FROM import_jobs WHERE user_id=:owner").param("owner", owner).query(Long.class).single();
        return new Page<>(items, page, size, total);
    }
    public RowMapper<ImportJob> mapper() {
        return (rs, row) -> new ImportJob(rs.getObject("id", UUID.class), rs.getLong("user_id"), rs.getString("original_filename"),
                rs.getString("storage_key"), rs.getString("status"), rs.getLong("last_record"), rs.getLong("processed_count"),
                rs.getLong("valid_count"), rs.getLong("invalid_count"), rs.getInt("attempt_count"), rs.getObject("claim_token", UUID.class),
                instant(rs,"lease_expires_at"), rs.getString("failure_summary"), instant(rs,"created_at"), instant(rs,"started_at"),
                instant(rs,"updated_at"), instant(rs,"completed_at"),
                "FAILED".equals(rs.getString("status")) && rs.getInt("attempt_count") < settings.maxAttempts());
    }
    private static Instant instant(ResultSet rs, String column) throws SQLException {
        var timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
