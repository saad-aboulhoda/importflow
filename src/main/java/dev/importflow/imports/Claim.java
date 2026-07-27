package dev.importflow.imports;
import java.util.UUID;
public record Claim(UUID jobId, UUID token, long userId, String storageKey, long lastRecord) { }
