package dev.importflow.imports;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@ConditionalOnProperty(name="importflow.worker-enabled", havingValue="true", matchIfMissing=true)
public class ImportWorker {
    private static final Logger log = LoggerFactory.getLogger(ImportWorker.class);
    private final JobClaims claims;
    private final ImportProcessor processor;
    private final ImportSettings settings;
    private final ThreadPoolExecutor pool;
    public ImportWorker(JobClaims claims, ImportProcessor processor, ImportSettings settings) {
        this.claims = claims; this.processor = processor; this.settings = settings;
        var sequence = new AtomicInteger();
        pool = new ThreadPoolExecutor(settings.workers(), settings.workers(), 0, TimeUnit.MILLISECONDS,
                new SynchronousQueue<>(), task -> new Thread(task, "import-worker-" + sequence.incrementAndGet()), new ThreadPoolExecutor.AbortPolicy());
    }
    @Scheduled(fixedDelayString="${importflow.poll-delay-ms:1000}", initialDelayString="${importflow.poll-delay-ms:1000}")
    public void poll() {
        try { claims.recoverExpired(); }
        catch (Exception e) { log.error("Could not recover expired import claims", e); return; }
        for (int i = 0; i < settings.workers(); i++) {
            try {
                pool.execute(() -> {
                    try { claims.claimNext().ifPresent(processor::process); }
                    catch (Exception e) { log.error("Worker could not claim an import", e); }
                });
            } catch (RejectedExecutionException busy) { break; }
        }
    }
    @PreDestroy public void stop() { pool.shutdownNow(); }
}
