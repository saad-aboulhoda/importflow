package dev.importflow.imports;

import dev.importflow.auth.Account;
import dev.importflow.shared.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/imports")
public class ImportController {
    private final UploadService uploads;
    private final JobRepository jobs;
    public ImportController(UploadService uploads, JobRepository jobs) { this.uploads = uploads; this.jobs = jobs; }
    @PostMapping(consumes="multipart/form-data")
    public ResponseEntity<Created> upload(@AuthenticationPrincipal Account account, @RequestParam("file") MultipartFile file) {
        UUID id = uploads.upload(account.id(), file);
        String url = "/api/imports/" + id;
        return ResponseEntity.status(HttpStatus.ACCEPTED).location(URI.create(url)).body(new Created(id, url));
    }
    @GetMapping public Page<ImportJob> list(@AuthenticationPrincipal Account account,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return jobs.findOwned(account.id(), page, size);
    }
    @GetMapping("/{id}") public ImportJob details(@AuthenticationPrincipal Account account, @PathVariable UUID id) {
        return jobs.findOwned(account.id(), id);
    }
    public record Created(UUID id, String statusUrl) { }
}
