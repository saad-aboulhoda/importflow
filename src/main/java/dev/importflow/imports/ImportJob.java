package dev.importflow.imports;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.UUID;

public record ImportJob(UUID id, @JsonIgnore long userId, String originalFilename, @JsonIgnore String storageKey,
        String status, long lastRecord, long processedCount, long validCount, long invalidCount,
        int attemptCount, @JsonIgnore UUID claimToken, Instant leaseExpiresAt, String failureSummary,
        Instant createdAt, Instant startedAt, Instant updatedAt, Instant completedAt, boolean retryEligible) { }
