package dev.importflow;

import dev.importflow.auth.Account;
import dev.importflow.imports.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetails;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UploadsIT extends PostgresIntegrationTest {
    @Autowired UploadService uploads;
    @Autowired UploadStorage storage;
    @Autowired JobRepository jobs;
    private Account account(String name) {
        long id = jdbc.queryForObject("INSERT INTO users(username,password_hash) VALUES (?,'hash') RETURNING id", Long.class, name);
        return new Account(id,name,"hash");
    }
    @Test void uploadStoresImmutableInputBeforeCreatingAnOwnerScopedPendingJob() throws Exception {
        var alice = account("alice"); var bob = account("bob");
        byte[] bytes = "sku,name,price,stock\nA,Keyboard,12.50,1\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var file = new MockMultipartFile("file", "../../products.csv", "text/csv", bytes);
        var response = mvc.perform(multipart("/api/imports").file(file).with(user(alice)).with(csrf()))
                .andExpect(status().isAccepted()).andExpect(header().exists("Location")).andReturn();
        String location = response.getResponse().getHeader("Location");
        UUID id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        var job = jobs.findOwned(alice.id(), id);
        assertThat(job.status()).isEqualTo("PENDING");
        assertThat(job.originalFilename()).isEqualTo("products.csv");
        assertThat(Files.readAllBytes(storage.resolve(job.storageKey()))).isEqualTo(bytes);
        mvc.perform(get(location).with(user(alice))).andExpect(status().isOk()).andExpect(jsonPath("$.storageKey").doesNotExist());
        mvc.perform(get(location).with(user(bob))).andExpect(status().isNotFound());
        mvc.perform(get("/api/imports").with(user(bob))).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(multipart("/api/imports").file(file).with(user(alice))).andExpect(status().isForbidden());
    }
    @Test void failedDatabaseInsertRemovesTheFile() throws Exception {
        try (var before = Files.list(Path.of("target/test-uploads"))) {
            long count = before.count();
            assertThatThrownBy(() -> uploads.upload(999999, new MockMultipartFile("file", "products.csv", "text/csv", "x".getBytes())))
                    .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
            try (var after = Files.list(Path.of("target/test-uploads"))) { assertThat(after.count()).isEqualTo(count); }
        }
    }
    @Test void storageRejectsEmptyOversizedAndTraversalInput() throws Exception {
        var small = new UploadStorage(new ImportSettings(Path.of("target/small-uploads"), 4, 2, 1, Duration.ofSeconds(30), 3));
        assertThatThrownBy(() -> small.store(new MockMultipartFile("file", new byte[0]))).hasMessageContaining("nonempty");
        assertThatThrownBy(() -> small.store(new MockMultipartFile("file", new byte[5]))).hasMessageContaining("upload limit");
        assertThatThrownBy(() -> small.resolve("../../outside.csv")).isInstanceOf(IllegalArgumentException.class);
        mvc.perform(multipart("/api/imports").file(new MockMultipartFile("file", new byte[0])).with(user(account("alice"))).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
    @Test void oversizedHttpUploadReturns413AndRepeatedRequestsCreateSeparateJobs() throws Exception {
        var alice = account("alice");
        var oversized = new MockMultipartFile("file","large.csv","text/csv",new byte[]{1}) {
            @Override public long getSize() { return 104857601L; }
        };
        mvc.perform(multipart("/api/imports").file(oversized).with(user(alice)).with(csrf()))
                .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.code").value("UPLOAD_TOO_LARGE"));
        var file = new MockMultipartFile("file","products.csv","text/csv","sku,name,price,stock\nA,One,1,1\n".getBytes());
        String first = mvc.perform(multipart("/api/imports").file(file).with(user(alice)).with(csrf()))
                .andExpect(status().isAccepted()).andReturn().getResponse().getHeader("Location");
        String second = mvc.perform(multipart("/api/imports").file(file).with(user(alice)).with(csrf()))
                .andExpect(status().isAccepted()).andReturn().getResponse().getHeader("Location");
        assertThat(first).isNotEqualTo(second);
        assertThat(jobs.findOwned(alice.id(),0,20).totalElements()).isEqualTo(2);
    }
}
