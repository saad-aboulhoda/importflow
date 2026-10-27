package dev.importflow;

import dev.importflow.auth.Account;
import dev.importflow.imports.*;
import dev.importflow.products.ProductValues;
import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReportsAndRetriesIT extends PostgresIntegrationTest {
    @Autowired UploadService uploads;
    @Autowired JobClaims claims;
    @Autowired JobRepository jobs;
    @Autowired BatchWriter batches;
    @Autowired ImportProcessor processor;
    private Account account(String username) {
        long id = jdbc.queryForObject("INSERT INTO users(username,password_hash) VALUES (?,'hash') RETURNING id",Long.class,username);
        return new Account(id,username,"hash");
    }
    private UUID upload(Account owner) {
        return uploads.upload(owner.id(),new MockMultipartFile("file","products.csv","text/csv",
                "sku,name,price,stock\nA,One,1,1\nBAD,Invalid,-1,1\nB,Two,2,2\n".getBytes(StandardCharsets.UTF_8)));
    }
    @Test void explicitRetryResumesAtTheCheckpointWithoutDuplicatingEffects() throws Exception {
        var alice = account("alice"); UUID id = upload(alice); Claim first = claims.claimNext().orElseThrow();
        batches.commit(first,0,List.of(new ProcessedRecord(1,new ProductValues("A","One",BigDecimal.ONE,1),"A",null),new ProcessedRecord(2,null,"BAD","price invalid")));
        claims.fail(first,"Simulated worker failure after a committed batch");
        mvc.perform(post("/api/imports/"+id+"/retry").with(user(alice)).with(csrf())).andExpect(status().isAccepted());
        assertThat(jobs.findOwned(alice.id(),id).lastRecord()).isEqualTo(2);
        processor.process(claims.claimNext().orElseThrow());
        var job = jobs.findOwned(alice.id(),id);
        assertThat(job.status()).isEqualTo("COMPLETED"); assertThat(job.attemptCount()).isEqualTo(2);
        assertThat(job.processedCount()).isEqualTo(3); assertThat(job.invalidCount()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products",Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM import_errors",Integer.class)).isEqualTo(1);
    }
    @Test void activeCompletedAndExhaustedRetriesReturnConflict() throws Exception {
        var alice = account("alice"); UUID id = upload(alice);
        conflict(alice,id);
        Claim running = claims.claimNext().orElseThrow(); conflict(alice,id);
        claims.complete(running); conflict(alice,id);
        UUID exhausted = upload(alice); Claim claim = claims.claimNext().orElseThrow(); claims.fail(claim,"Failure");
        jdbc.update("UPDATE import_jobs SET attempt_count=3 WHERE id=?",exhausted);
        conflict(alice,exhausted);
    }
    private void conflict(Account owner, UUID id) throws Exception {
        mvc.perform(post("/api/imports/"+id+"/retry").with(user(owner)).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
    }
    @Test void errorPagesAndCsvReportsAreBoundedQuotedAndSpreadsheetSafe() throws Exception {
        var alice = account("alice"); UUID id = upload(alice); Claim claim = claims.claimNext().orElseThrow();
        batches.commit(claim,0,List.of(new ProcessedRecord(1,null,"=SUM(1,2)","bad, \"quoted\"\nmessage"),new ProcessedRecord(2,null,"B","another error")));
        mvc.perform(get("/api/imports/"+id+"/errors").param("size","1").with(user(alice)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.items[0].recordNumber").value(1));
        mvc.perform(get("/api/imports/"+id+"/errors").param("size","101").with(user(alice))).andExpect(status().isBadRequest());
        var result = mvc.perform(get("/api/imports/"+id+"/errors.csv").with(user(alice)))
                .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Cache-Control","no-store")).andReturn();
        try (var csv = CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true).get().parse(new StringReader(result.getResponse().getContentAsString(StandardCharsets.UTF_8)))) {
            var records = csv.getRecords(); assertThat(records).hasSize(2);
            assertThat(records.getFirst().get("sku")).isEqualTo("'=SUM(1,2)");
            assertThat(records.getFirst().get("error")).isEqualTo("bad, \"quoted\"\nmessage");
        }
    }
    @Test void allImportReportsAndRetryOperationsDenyForeignOwners() throws Exception {
        var alice = account("alice"); var bob = account("bob"); UUID id = upload(alice);
        for (String suffix : List.of("", "/errors", "/errors.csv")) {
            mvc.perform(get("/api/imports/"+id+suffix).with(user(bob))).andExpect(status().isNotFound());
        }
        mvc.perform(post("/api/imports/"+id+"/retry").with(user(bob)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/api/imports/"+id+"/retry").with(user(alice))).andExpect(status().isForbidden());
        mvc.perform(get("/api/imports").param("size","101").with(user(alice))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/imports/not-a-uuid").with(user(alice))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/imports/"+UUID.randomUUID()).with(user(alice))).andExpect(status().isNotFound());
    }
    @Test void largeReportsCrossKeysetChunkBoundariesWithoutMissingOrDuplicatingRecords() throws Exception {
        var alice = account("alice"); UUID id = upload(alice);
        jdbc.update("INSERT INTO import_errors(job_id,record_number,sku_excerpt,message) SELECT ?, n, 'SKU-' || n, 'invalid price' FROM generate_series(1,1001) n",id);
        var response = mvc.perform(get("/api/imports/"+id+"/errors.csv").with(user(alice))).andExpect(status().isOk()).andReturn();
        try (var csv = CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true).get().parse(new StringReader(response.getResponse().getContentAsString(StandardCharsets.UTF_8)))) {
            var records = csv.getRecords(); assertThat(records).hasSize(1001);
            assertThat(records.getFirst().get("record_number")).isEqualTo("1");
            assertThat(records.getLast().get("record_number")).isEqualTo("1001");
            assertThat(records.stream().map(row -> row.get("record_number")).distinct().count()).isEqualTo(1001);
        }
    }
}
