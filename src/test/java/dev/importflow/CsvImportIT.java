package dev.importflow;

import dev.importflow.imports.*;
import dev.importflow.products.ProductValues;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class CsvImportIT extends PostgresIntegrationTest {
    @Autowired UploadService uploads;
    @Autowired UploadStorage storage;
    @Autowired JobRepository jobs;
    @Autowired JobClaims claims;
    @Autowired ImportProcessor processor;
    @Autowired BatchWriter batches;
    private long owner() { return jdbc.queryForObject("INSERT INTO users(username,password_hash) VALUES ('alice','hash') RETURNING id", Long.class); }
    private UUID upload(long owner, String csv) { return uploads.upload(owner, new MockMultipartFile("file","products.csv","text/csv",csv.getBytes(StandardCharsets.UTF_8))); }
    private ImportJob process(long owner, String csv) {
        UUID id = upload(owner, csv);
        processor.process(claims.claimNext().orElseThrow());
        return jobs.findOwned(owner,id);
    }
    @Test void bomQuotedValuesDuplicateSkusAndPartialFinalBatchAreSupported() {
        long owner = owner();
        var job = process(owner, "\uFEFFsku,name,price,stock\r\nA,\"Keyboard, mechanical\",499.90,25\r\nB,\"Mouse\nwireless\",149.00,40\r\nA,Final keyboard,599.00,10\r\n");
        assertThat(job.status()).isEqualTo("COMPLETED");
        assertThat(job.processedCount()).isEqualTo(3); assertThat(job.validCount()).isEqualTo(3); assertThat(job.invalidCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE sku='A'", String.class)).isEqualTo("Final keyboard");
        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE sku='B'", String.class)).isEqualTo("Mouse\nwireless");
        assertThat(job.lastRecord()).isEqualTo(3); assertThat(job.completedAt()).isNotNull();
    }
    @Test void invalidValuesRejectRecordsAndKeepTheLastValidDuplicate() {
        long owner = owner();
        var job = process(owner, "sku,name,price,stock\nA,Good,1.00,1\nA,Invalid,1.999,-1\n,Empty SKU,-2,2147483648\nB,Also good,0,0\n");
        assertThat(job.status()).isEqualTo("COMPLETED");
        assertThat(job.processedCount()).isEqualTo(4); assertThat(job.validCount()).isEqualTo(2); assertThat(job.invalidCount()).isEqualTo(2);
        assertThat(jdbc.queryForList("SELECT record_number FROM import_errors ORDER BY record_number", Long.class)).containsExactly(2L,3L);
        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE sku='A'", String.class)).isEqualTo("Good");
    }
    @Test void missingHeadersMalformedQuotesAndInconsistentColumnsFailClearly() {
        long owner = owner();
        for (String csv : List.of("sku,name\nA,Product\n", "sku,name,price,stock\nA,\"unterminated,1,2", "sku,name,price,stock\nA,Too few,1\n", "sku,name,price,stock,sku\nA,Duplicate,1,2,B\n")) {
            var job = process(owner, csv);
            assertThat(job.status()).isEqualTo("FAILED"); assertThat(job.failureSummary()).isNotBlank();
            assertThat(job.lastRecord()).isZero();
        }
    }
    @Test void aLaterStructuralFailurePreservesEarlierCommittedBatches() {
        long owner = owner();
        var job = process(owner, "sku,name,price,stock\nA,One,1,1\nB,Two,2,2\nC,\"unterminated,3,3");
        assertThat(job.status()).isEqualTo("FAILED"); assertThat(job.lastRecord()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products", Integer.class)).isEqualTo(2);
    }
    @Test void rollbackPreservesPreviousCheckpointProductsAndErrors() {
        long owner = owner(); UUID id = upload(owner,"sku,name,price,stock\nA,One,1,1\n");
        Claim claim = claims.claimNext().orElseThrow();
        batches.commit(claim,0,List.of(new ProcessedRecord(1,new ProductValues("A","One",BigDecimal.ONE,1),"A",null)));
        assertThatThrownBy(() -> batches.commit(claim,1,List.of(
                new ProcessedRecord(2,new ProductValues("B","Two",BigDecimal.TEN,2),"B",null),
                new ProcessedRecord(3,null,"C","x".repeat(1001)))))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        var job = jobs.findOwned(owner,id);
        assertThat(job.lastRecord()).isEqualTo(1); assertThat(job.validCount()).isEqualTo(1); assertThat(job.invalidCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM import_errors", Integer.class)).isZero();
    }
    @Test void headerOnlyInputCompletesAndUnreadableInputFails() throws Exception {
        long owner = owner();
        assertThat(process(owner,"sku,name,price,stock\n").status()).isEqualTo("COMPLETED");
        UUID id = upload(owner,"sku,name,price,stock\nA,One,1,1\n");
        storage.delete(jobs.findOwned(owner,id).storageKey());
        processor.process(claims.claimNext().orElseThrow());
        assertThat(jobs.findOwned(owner,id).status()).isEqualTo("FAILED");
        assertThat(jobs.findOwned(owner,id).failureSummary()).isEqualTo("Input file could not be read as UTF-8 CSV");
    }
    @Test void duplicateSkusWithinOneBatchCountAllValidRecordsAndKeepTheLastValidValue() {
        long owner = owner();
        var job = process(owner,"sku,name,price,stock\nA,First,1,1\nA,Second,2,2\nA,Rejected,1.111,1\n");
        assertThat(job.status()).isEqualTo("COMPLETED"); assertThat(job.validCount()).isEqualTo(2); assertThat(job.invalidCount()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT name FROM products WHERE sku='A'",String.class)).isEqualTo("Second");
    }
    @Test void invalidUtf8IsAJobFailureRatherThanSilentlyReplacingCharacters() {
        long owner = owner();
        UUID id = uploads.upload(owner,new MockMultipartFile("file","bad-utf8.csv","text/csv",new byte[]{(byte)0xC3,0x28}));
        processor.process(claims.claimNext().orElseThrow());
        var job = jobs.findOwned(owner,id);
        assertThat(job.status()).isEqualTo("FAILED"); assertThat(job.failureSummary()).contains("UTF-8");
        assertThat(job.lastRecord()).isZero();
    }
}
