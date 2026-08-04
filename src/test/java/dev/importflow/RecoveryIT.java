package dev.importflow;

import dev.importflow.imports.*;
import dev.importflow.products.ProductValues;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

class RecoveryIT extends PostgresIntegrationTest {
    @Autowired JobClaims claims;
    @Autowired JobRepository jobs;
    @Autowired BatchWriter batches;
    @Autowired ImportProcessor processor;
    @Autowired UploadService uploads;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient client;
    private long owner() { return jdbc.queryForObject("INSERT INTO users(username,password_hash) VALUES ('alice','hash') RETURNING id", Long.class); }
    private UUID upload(long owner, String csv) { return uploads.upload(owner, new MockMultipartFile("file","products.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8))); }
    private void expire(UUID id) { jdbc.update("UPDATE import_jobs SET lease_expires_at=clock_timestamp()-interval '1 second' WHERE id=?", id); }
    private ProcessedRecord valid(long number, String sku) { return new ProcessedRecord(number,new ProductValues(sku,"Product " + sku,BigDecimal.ONE,1),sku,null); }

    @Test void competingWorkersReceiveDifferentClaims() throws Exception {
        long owner = owner();
        upload(owner,"sku,name,price,stock\nA,One,1,1\n"); upload(owner,"sku,name,price,stock\nB,Two,2,2\n");
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Claim> contender = () -> { assertThat(start.await(10,TimeUnit.SECONDS)).isTrue(); return claims.claimNext().orElseThrow(); };
            var a = pool.submit(contender); var b = pool.submit(contender); start.countDown();
            Claim first = a.get(10,TimeUnit.SECONDS), second = b.get(10,TimeUnit.SECONDS);
            assertThat(first.jobId()).isNotEqualTo(second.jobId()); assertThat(first.token()).isNotEqualTo(second.token());
            assertThat(claims.claimNext()).isEmpty();
        }
    }
    @Test void claimingSkipsALockedJobInsteadOfWaiting() throws Exception {
        long owner = owner(); UUID first = upload(owner,"sku,name,price,stock\nA,One,1,1\n");
        UUID second = upload(owner,"sku,name,price,stock\nB,Two,2,2\n");
        try (var pool = Executors.newSingleThreadExecutor()) {
            transactions.executeWithoutResult(tx -> {
                client.sql("SELECT id FROM import_jobs WHERE id=:id FOR UPDATE").param("id",first).query(UUID.class).single();
                try { assertThat(pool.submit(() -> claims.claimNext().orElseThrow()).get(10,TimeUnit.SECONDS).jobId()).isEqualTo(second); }
                catch (Exception e) { throw new AssertionError(e); }
            });
        }
    }
    @Test void recoveryResumesCommittedLogicalRecordsWithoutDuplicateProductsOrErrors() {
        long owner = owner();
        UUID id = upload(owner,"sku,name,price,stock\nA,Original,1,1\nBAD,Invalid,-1,1\nA,Updated,2,2\nB,Another,3,3\nBAD2,Invalid,1,-1\n");
        Claim old = claims.claimNext().orElseThrow();
        batches.commit(old,0,List.of(valid(1,"A"),new ProcessedRecord(2,null,"BAD","price is invalid")));
        expire(id); assertThat(claims.recoverExpired()).isEqualTo(1);
        assertThat(jobs.findOwned(owner,id).status()).isEqualTo("PENDING");
        Claim replacement = claims.claimNext().orElseThrow();
        assertThat(replacement.lastRecord()).isEqualTo(2); assertThat(replacement.token()).isNotEqualTo(old.token());
        processor.process(replacement);
        ImportJob job = jobs.findOwned(owner,id);
        assertThat(job.status()).isEqualTo("COMPLETED"); assertThat(job.attemptCount()).isEqualTo(2);
        assertThat(job.processedCount()).isEqualTo(5); assertThat(job.validCount()).isEqualTo(3); assertThat(job.invalidCount()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE sku='A'", String.class)).isEqualTo("Updated");
        assertThat(jdbc.queryForList("SELECT record_number FROM import_errors ORDER BY record_number",Long.class)).containsExactly(2L,5L);
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT (job_id,record_number)) FROM import_errors", Integer.class)).isEqualTo(2);
    }
    @Test void expiredAndSupersededClaimsCannotWriteRenewCompleteOrFail() {
        long owner = owner(); UUID id = upload(owner,"sku,name,price,stock\nA,One,1,1\n");
        Claim old = claims.claimNext().orElseThrow(); expire(id);
        assertThatThrownBy(() -> batches.commit(old,0,List.of(valid(1,"STALE")))).isInstanceOf(StaleClaimException.class);
        assertThatThrownBy(() -> claims.renew(old)).isInstanceOf(StaleClaimException.class);
        claims.recoverExpired(); Claim replacement = claims.claimNext().orElseThrow();
        assertThatThrownBy(() -> batches.commit(old,0,List.of(valid(1,"STALE")))).isInstanceOf(StaleClaimException.class);
        assertThatThrownBy(() -> claims.renew(old)).isInstanceOf(StaleClaimException.class);
        assertThatThrownBy(() -> claims.complete(old)).isInstanceOf(StaleClaimException.class);
        assertThatThrownBy(() -> claims.fail(old,"old worker")).isInstanceOf(StaleClaimException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products",Integer.class)).isZero();
        assertThat(jobs.findOwned(owner,id).claimToken()).isEqualTo(replacement.token());
        claims.renew(replacement); batches.commit(replacement,0,List.of(valid(1,"CURRENT")));
        assertThat(jdbc.queryForObject("SELECT sku FROM products",String.class)).isEqualTo("CURRENT");
    }
    @Test void recoveryStopsAtTheConfiguredAttemptLimit() {
        long owner = owner(); UUID id = upload(owner,"sku,name,price,stock\nA,One,1,1\n");
        for (int attempt = 1; attempt <= 3; attempt++) {
            Claim claim = claims.claimNext().orElseThrow(); assertThat(claim.jobId()).isEqualTo(id);
            expire(id); assertThat(claims.recoverExpired()).isEqualTo(1);
            assertThat(jobs.findOwned(owner,id).attemptCount()).isEqualTo(attempt);
        }
        var job = jobs.findOwned(owner,id);
        assertThat(job.status()).isEqualTo("FAILED"); assertThat(job.retryEligible()).isFalse();
        assertThat(job.failureSummary()).contains("maximum processing attempts");
        assertThat(claims.claimNext()).isEmpty(); assertThat(claims.recoverExpired()).isZero();
    }
    @Test void replayingACommittedBatchIsRejectedBeforeAnyEffects() {
        long owner = owner(); UUID id = upload(owner,"sku,name,price,stock\nA,One,1,1\n");
        Claim claim = claims.claimNext().orElseThrow();
        var batch = List.of(new ProcessedRecord(1,null,"BAD","invalid price"));
        batches.commit(claim,0,batch);
        assertThatThrownBy(() -> batches.commit(claim,0,batch)).isInstanceOf(StaleClaimException.class);
        assertThat(jobs.findOwned(owner,id).invalidCount()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM import_errors",Integer.class)).isEqualTo(1);
    }
    @Test void lockedInFlightBatchesAreNotRecoveredAndRenewalUsesDatabaseTime() {
        long owner = owner(); UUID id = upload(owner,"sku,name,price,stock\nA,One,1,1\n");
        Claim claim = claims.claimNext().orElseThrow();
        try (var pool = Executors.newSingleThreadExecutor()) {
            transactions.executeWithoutResult(tx -> {
                client.sql("SELECT id FROM import_jobs WHERE id=:id FOR UPDATE").param("id",id).query(UUID.class).single();
                expire(id);
                try { assertThat(pool.submit(claims::recoverExpired).get(10,TimeUnit.SECONDS)).isZero(); }
                catch (Exception e) { throw new AssertionError(e); }
                // Restore a live, near-expiry lease while holding the same lock.
                jdbc.update("UPDATE import_jobs SET lease_expires_at=clock_timestamp()+interval '5 seconds' WHERE id=?",id);
            });
        }
        claims.renew(claim);
        assertThat(jdbc.queryForObject("SELECT lease_expires_at > clock_timestamp()+interval '20 seconds' FROM import_jobs WHERE id=?",Boolean.class,id)).isTrue();
    }
}
