package dev.importflow.imports;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.Optional;
import java.util.UUID;

@Service
public class JobClaims {
    private final JdbcClient jdbc;
    private final TransactionTemplate transactions;
    private final JobRepository jobs;
    private final ImportSettings settings;
    public JobClaims(JdbcClient jdbc, TransactionTemplate transactions, JobRepository jobs, ImportSettings settings) {
        this.jdbc = jdbc; this.transactions = transactions; this.jobs = jobs; this.settings = settings;
    }
    public Optional<Claim> claimNext() {
        return transactions.execute(tx -> {
            var next = jdbc.sql("""
                    SELECT * FROM import_jobs WHERE status='PENDING' AND attempt_count < :max
                    ORDER BY created_at,id LIMIT 1 FOR UPDATE SKIP LOCKED
                    """).param("max", settings.maxAttempts()).query(jobs.mapper()).optional();
            if (next.isEmpty()) { return Optional.empty(); }
            ImportJob job = next.get();
            UUID token = UUID.randomUUID();
            jdbc.sql("""
                    UPDATE import_jobs SET status='RUNNING',claim_token=:token,
                    lease_expires_at=clock_timestamp() + (:lease * interval '1 millisecond'),attempt_count=attempt_count+1,
                    started_at=coalesce(started_at,clock_timestamp()),updated_at=clock_timestamp(),failure_summary=NULL,completed_at=NULL
                    WHERE id=:id
                    """).param("id", job.id()).param("token", token).param("lease", settings.leaseDuration().toMillis()).update();
            return Optional.of(new Claim(job.id(), token, job.userId(), job.storageKey(), job.lastRecord()));
        });
    }
    /** Must be called inside the write transaction; the row lock is held until every effect commits. */
    ImportJob lockAuthorized(Claim claim) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) { throw new IllegalStateException("Claim validation requires a transaction"); }
        var job = jdbc.sql("SELECT * FROM import_jobs WHERE id=:id FOR UPDATE").param("id", claim.jobId())
                .query(jobs.mapper()).optional().orElseThrow(StaleClaimException::new);
        if (!"RUNNING".equals(job.status()) || !claim.token().equals(job.claimToken()) || claim.userId() != job.userId()) { throw new StaleClaimException(); }
        // A separate query deliberately reads database time AFTER any wait for the row lock.
        boolean live = jdbc.sql("SELECT lease_expires_at > clock_timestamp() FROM import_jobs WHERE id=:id")
                .param("id", claim.jobId()).query(Boolean.class).single();
        if (!live) { throw new StaleClaimException(); }
        return job;
    }
    void extendLocked(Claim claim) {
        jdbc.sql("UPDATE import_jobs SET lease_expires_at=clock_timestamp() + (:lease * interval '1 millisecond'),updated_at=clock_timestamp() WHERE id=:id")
                .param("id", claim.jobId()).param("lease", settings.leaseDuration().toMillis()).update();
    }
    public void complete(Claim claim) {
        transactions.executeWithoutResult(tx -> { lockAuthorized(claim); terminal(claim, "COMPLETED", null); });
    }
    public void fail(Claim claim, String reason) {
        transactions.executeWithoutResult(tx -> { lockAuthorized(claim); terminal(claim, "FAILED", reason.substring(0, Math.min(reason.length(), 500))); });
    }
    private void terminal(Claim claim, String status, String reason) {
        jdbc.sql("""
                UPDATE import_jobs SET status=:status,claim_token=NULL,lease_expires_at=NULL,failure_summary=:reason,
                updated_at=clock_timestamp(),completed_at=clock_timestamp() WHERE id=:id
                """).param("id", claim.jobId()).param("status", status).param("reason", reason, java.sql.Types.VARCHAR).update();
    }
}
