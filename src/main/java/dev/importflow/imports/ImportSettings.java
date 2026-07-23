package dev.importflow.imports;

import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import java.nio.file.Path;
import java.time.Duration;

@Validated
@ConfigurationProperties("importflow")
public record ImportSettings(@NotNull Path storageDirectory, @Min(1) long maxUploadBytes,
        @Min(1) @Max(5000) int batchSize, @Min(1) @Max(16) int workers,
        @NotNull Duration leaseDuration, @Min(1) @Max(100) int maxAttempts) {
    @AssertTrue(message="lease-duration must be between 2 seconds and 1 hour")
    public boolean isLeaseDurationValid() {
        return leaseDuration != null && leaseDuration.toMillis() >= 2000 && leaseDuration.toHours() < 1;
    }
}
