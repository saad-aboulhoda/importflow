package dev.importflow.imports;

import dev.importflow.products.ProductValues;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

@Service
public class BatchWriter {
    private final JdbcTemplate jdbc;
    private final JdbcClient client;
    private final JobClaims claims;
    private final TransactionTemplate transactions;
    public BatchWriter(JdbcTemplate jdbc, JdbcClient client, JobClaims claims, TransactionTemplate transactions) {
        this.jdbc = jdbc; this.client = client; this.claims = claims; this.transactions = transactions;
    }
    public void commit(Claim claim, long expectedCheckpoint, List<ProcessedRecord> records) {
        if (records.isEmpty()) { return; }
        long number = expectedCheckpoint;
        for (ProcessedRecord record : records) {
            if (record.number() != ++number) { throw new IllegalArgumentException("Batch record numbers must be contiguous after the checkpoint"); }
        }
        transactions.executeWithoutResult(tx -> {
            ImportJob job = claims.lockAuthorized(claim);
            if (job.lastRecord() != expectedCheckpoint) { throw new StaleClaimException(); }
            // Deduplicate only the product effects; every valid logical record still contributes to counters.
            // Stable SKU lock order also avoids opposite-order upsert deadlocks between imports.
            var latest = new TreeMap<String, ProductValues>();
            var errors = new ArrayList<Object[]>();
            long valid = 0;
            for (ProcessedRecord record : records) {
                if (record.valid()) { latest.put(record.product().sku(), record.product()); valid++; }
                else { errors.add(new Object[]{claim.jobId(), record.number(), record.skuExcerpt(), record.error()}); }
            }
            var products = new ArrayList<Object[]>();
            latest.values().forEach(p -> products.add(new Object[]{job.userId(), p.sku(), p.name(), p.price(), p.stock()}));
            if (!products.isEmpty()) {
                jdbc.batchUpdate("""
                        INSERT INTO products(user_id,sku,name,price,stock) VALUES (?,?,?,?,?)
                        ON CONFLICT (user_id,sku) DO UPDATE SET name=excluded.name,price=excluded.price,stock=excluded.stock,updated_at=clock_timestamp()
                        """, products);
            }
            if (!errors.isEmpty()) {
                jdbc.batchUpdate("INSERT INTO import_errors(job_id,record_number,sku_excerpt,message) VALUES (?,?,?,?) ON CONFLICT (job_id,record_number) DO NOTHING", errors);
            }
            client.sql("""
                    UPDATE import_jobs SET last_record=:last,processed_count=processed_count+:processed,
                    valid_count=valid_count+:valid,invalid_count=invalid_count+:invalid,updated_at=clock_timestamp() WHERE id=:id
                    """).param("id", job.id()).param("last", records.getLast().number()).param("processed", records.size())
                    .param("valid", valid).param("invalid", errors.size()).update();
            claims.extendLocked(claim);
        });
    }
}
