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
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@RestController
@RequestMapping("/api/imports")
public class ImportController {
    private final UploadService uploads;
    private final JobRepository jobs;
    private final ErrorRepository errors;
    private final ErrorReport reports;
    private final RetryService retries;
    public ImportController(UploadService uploads, JobRepository jobs, ErrorRepository errors, ErrorReport reports, RetryService retries) {
        this.uploads = uploads; this.jobs = jobs; this.errors = errors; this.reports = reports; this.retries = retries;
    }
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
    @GetMapping("/{id}/errors")
    public Page<ImportError> errors(@AuthenticationPrincipal Account account, @PathVariable UUID id,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return errors.findOwned(account.id(),id,page,size);
    }
    @GetMapping("/{id}/errors.csv")
    public void report(@AuthenticationPrincipal Account account, @PathVariable UUID id, HttpServletResponse response) throws IOException {
        jobs.findOwned(account.id(),id);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition","attachment; filename=\"import-" + id + "-errors.csv\"");
        response.setHeader("Cache-Control","no-store");
        reports.write(account.id(),id,response.getWriter());
    }
    @PostMapping("/{id}/retry")
    public ResponseEntity<Created> retry(@AuthenticationPrincipal Account account, @PathVariable UUID id) {
        retries.retry(account.id(),id);
        String url = "/api/imports/" + id;
        return ResponseEntity.status(HttpStatus.ACCEPTED).location(URI.create(url)).body(new Created(id,url));
    }
}
