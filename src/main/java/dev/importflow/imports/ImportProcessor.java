package dev.importflow.imports;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.util.ArrayList;

@Service
public class ImportProcessor {
    private static final Logger log = LoggerFactory.getLogger(ImportProcessor.class);
    private final UploadStorage storage;
    private final ImportSettings settings;
    private final RowValidator validator;
    private final BatchWriter batches;
    private final JobClaims claims;
    public ImportProcessor(UploadStorage storage, ImportSettings settings, RowValidator validator, BatchWriter batches, JobClaims claims) {
        this.storage = storage; this.settings = settings; this.validator = validator; this.batches = batches; this.claims = claims;
    }
    public void process(Claim claim) {
        long heartbeatAt = System.nanoTime();
        long heartbeatInterval = settings.leaseDuration().toNanos() / 3;
        try (var input = new CsvInput(storage.resolve(claim.storageKey()))) {
            long checkpoint = claim.lastRecord(), lastSeen = 0;
            var batch = new ArrayList<ProcessedRecord>(settings.batchSize());
            org.apache.commons.csv.CSVRecord record;
            while ((record = input.next()) != null) {
                if (Thread.currentThread().isInterrupted()) { return; }
                if (System.nanoTime() - heartbeatAt >= heartbeatInterval) {
                    // This runs while skipping committed records too: a long rescan must renew its claim.
                    claims.renew(claim);
                    heartbeatAt = System.nanoTime();
                }
                lastSeen = record.getRecordNumber();
                if (lastSeen <= checkpoint) { continue; }
                batch.add(validator.validate(record));
                if (batch.size() == settings.batchSize()) {
                    batches.commit(claim, checkpoint, batch);
                    checkpoint = batch.getLast().number();
                    batch.clear();
                    heartbeatAt = System.nanoTime();
                }
            }
            if (lastSeen < checkpoint) { throw new ImportFailure("Input ended before the last committed logical record"); }
            if (!batch.isEmpty()) { batches.commit(claim, checkpoint, batch); }
            claims.complete(claim);
        } catch (StaleClaimException stale) {
            log.info("Stopped stale claim for job {}", claim.jobId());
        } catch (Exception failure) {
            String reason = failure instanceof ImportFailure ? failure.getMessage()
                    : failure instanceof IOException ? "Input file could not be read as UTF-8 CSV"
                    : failure instanceof DataAccessException ? "Database batch could not be committed; earlier committed progress was preserved"
                    : "Import processing failed; earlier committed progress was preserved";
            if (failure instanceof ImportFailure || failure instanceof IOException) { log.warn("Import {} failed: {}", claim.jobId(), reason); }
            else { log.warn("Import {} failed", claim.jobId(), failure); }
            try { claims.fail(claim, reason); }
            catch (StaleClaimException stale) { log.info("Failure belongs to stale claim for job {}", claim.jobId()); }
            catch (Exception unavailable) { log.error("Could not record failure for job {}; lease recovery will handle it", claim.jobId(), unavailable); }
        }
    }
}
