package dev.importflow.imports;

import dev.importflow.shared.Page;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public class ErrorRepository {
    private static final RowMapper<ImportError> MAPPER = (rs,row) -> new ImportError(rs.getLong("record_number"),rs.getString("sku_excerpt"),rs.getString("message"));
    private final JdbcClient jdbc;
    private final JobRepository jobs;
    public ErrorRepository(JdbcClient jdbc, JobRepository jobs) { this.jdbc = jdbc; this.jobs = jobs; }
    public Page<ImportError> findOwned(long owner, UUID job, int page, int size) {
        long offset = Page.offset(page,size);
        jobs.findOwned(owner,job);
        var items = jdbc.sql("""
                SELECT e.* FROM import_errors e JOIN import_jobs j ON j.id=e.job_id
                WHERE e.job_id=:job AND j.user_id=:owner ORDER BY e.record_number LIMIT :size OFFSET :offset
                """).param("job",job).param("owner",owner).param("size",size).param("offset",offset).query(MAPPER).list();
        long total = jdbc.sql("SELECT count(*) FROM import_errors e JOIN import_jobs j ON j.id=e.job_id WHERE e.job_id=:job AND j.user_id=:owner")
                .param("job",job).param("owner",owner).query(Long.class).single();
        return new Page<>(items,page,size,total);
    }
    public List<ImportError> chunk(long owner, UUID job, long after) {
        return jdbc.sql("""
                SELECT e.* FROM import_errors e JOIN import_jobs j ON j.id=e.job_id
                WHERE e.job_id=:job AND j.user_id=:owner AND e.record_number > :after ORDER BY e.record_number LIMIT 500
                """).param("job",job).param("owner",owner).param("after",after).query(MAPPER).list();
    }
}
