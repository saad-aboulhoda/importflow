package dev.importflow.imports;

import dev.importflow.shared.ApiException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;

@Service
public class RetryService {
    private final JdbcClient jdbc;
    private final JobRepository jobs;
    private final ImportSettings settings;
    private final TransactionTemplate transactions;
    public RetryService(JdbcClient jdbc, JobRepository jobs, ImportSettings settings, TransactionTemplate transactions) {
        this.jdbc = jdbc; this.jobs = jobs; this.settings = settings; this.transactions = transactions;
    }
    public void retry(long owner, UUID id) {
        transactions.executeWithoutResult(tx -> {
            var job = jdbc.sql("SELECT * FROM import_jobs WHERE id=:id AND user_id=:owner FOR UPDATE")
                    .param("id",id).param("owner",owner).query(jobs.mapper()).optional().orElseThrow(ApiException::notFound);
            if (!"FAILED".equals(job.status())) { throw ApiException.conflict("Only failed imports can be retried"); }
            if (job.attemptCount() >= settings.maxAttempts()) { throw ApiException.conflict("Maximum processing attempts exhausted"); }
            jdbc.sql("UPDATE import_jobs SET status='PENDING',failure_summary=NULL,completed_at=NULL,updated_at=clock_timestamp() WHERE id=:id")
                    .param("id",id).update();
        });
    }
}
