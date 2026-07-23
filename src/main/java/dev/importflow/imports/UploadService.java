package dev.importflow.imports;

import dev.importflow.shared.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.UUID;

@Service
public class UploadService {
    private final UploadStorage storage;
    private final JobRepository jobs;
    public UploadService(UploadStorage storage, JobRepository jobs) { this.storage = storage; this.jobs = jobs; }
    public UUID upload(long owner, MultipartFile file) {
        String key;
        try { key = storage.store(file); }
        catch (IOException e) { throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE", "Unable to store the uploaded CSV"); }
        try { return jobs.create(owner, filename(file.getOriginalFilename()), key); }
        catch (RuntimeException failedInsert) {
            try { storage.delete(key); } catch (IOException cleanup) { failedInsert.addSuppressed(cleanup); }
            throw failedInsert;
        }
    }
    private static String filename(String original) {
        if (original == null || original.isBlank()) { return "upload.csv"; }
        String leaf = original.replace('\\', '/');
        leaf = leaf.substring(leaf.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "");
        return leaf.isBlank() ? "upload.csv" : leaf.substring(0, Math.min(leaf.length(), 255));
    }
}
