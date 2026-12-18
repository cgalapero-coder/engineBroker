package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.config.InstrumentExtractionProperties;
import com.gtech.automaticbroker.enginebroker.domain.entity.ExtractedInstrument;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionJob;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionJob.JobError;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionJob.Status;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionResult;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionService;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderTimeoutException;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderUnavailableException;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidResearchRequestException;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Runs instrument extractions in the background, one AI call per text, so callers never wait for the model.
 * Jobs live in memory: after a restart a caller resubmitting its key starts the job again.
 */
@Service
public class InstrumentExtractionJobService {
    private static final Logger LOGGER = LoggerFactory.getLogger(InstrumentExtractionJobService.class);

    private final InstrumentExtractionService extraction;
    private final InstrumentExtractionProperties properties;
    private final Clock clock;
    private final ExecutorService executor;
    private final AiCallGate gate;
    private final Map<String, InstrumentExtractionJob> jobs = new ConcurrentHashMap<>();

    @Autowired
    public InstrumentExtractionJobService(InstrumentExtractionService extraction,
                                          InstrumentExtractionProperties properties, AiCallGate gate) {
        this(extraction, properties, gate, Clock.systemUTC(), new ThreadPoolExecutor(properties.concurrency(),
                properties.concurrency(), 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(properties.maxQueuedJobs()),
                Thread.ofPlatform().name("instrument-extraction-", 0).factory()));
    }

    InstrumentExtractionJobService(InstrumentExtractionService extraction, InstrumentExtractionProperties properties,
                                   AiCallGate gate, Clock clock, ExecutorService executor) {
        this.gate = gate;
        this.extraction = extraction;
        this.properties = properties;
        this.clock = clock;
        this.executor = executor;
    }

    /** Starts the job of this key, or returns it unchanged when it already exists. */
    public InstrumentExtractionJob submit(String jobKey, InstrumentExtractionRequest request) {
        boolean hasTitle = request.title() != null && !request.title().isBlank();
        if (!hasTitle && request.texts().isEmpty()) {
            throw new InvalidResearchRequestException("Instrument extraction requires a title or at least one text");
        }
        evictExpired();
        int texts = Math.max(1, request.texts().size());
        InstrumentExtractionJob queued = new InstrumentExtractionJob(jobKey, Status.QUEUED, texts, 0, 0,
                clock.instant(), null, null, null);
        InstrumentExtractionJob existing = jobs.putIfAbsent(jobKey, queued);
        if (existing != null) return existing;
        try {
            executor.execute(() -> run(jobKey, request));
        } catch (RejectedExecutionException exception) {
            jobs.remove(jobKey);
            throw new AiProviderUnavailableException("Too many extraction jobs are waiting; try again later",
                    exception);
        }
        LOGGER.info("Instrument extraction job queued jobKey={} texts={}", jobKey, texts);
        return queued;
    }

    public Optional<InstrumentExtractionJob> find(String jobKey) {
        return Optional.ofNullable(jobs.get(jobKey));
    }

    private void run(String jobKey, InstrumentExtractionRequest request) {
        List<List<String>> parts = request.texts().isEmpty()
                ? List.of(List.of())
                : request.texts().stream().map(List::of).toList();
        Map<String, ExtractedInstrument> instruments = new LinkedHashMap<>();
        int discarded = 0;
        int failed = 0;
        RuntimeException lastFailure = null;
        update(jobKey, job -> withProgress(job, Status.RUNNING, 0, 0));
        for (int index = 0; index < parts.size(); index++) {
            try {
                List<String> texts = parts.get(index);
                InstrumentExtractionResult partial = gate.call(() -> extraction.extract(
                        new InstrumentExtractionRequest(request.url(), request.title(), texts)));
                discarded += partial.discardedCount();
                for (ExtractedInstrument instrument : partial.instruments()) {
                    if (instruments.size() >= properties.maxInstrumentsPerJob()) {
                        discarded++;
                        continue;
                    }
                    instruments.putIfAbsent(identity(instrument), instrument);
                }
            } catch (RuntimeException exception) {
                failed++;
                lastFailure = exception;
                LOGGER.warn("Instrument extraction job {} text {} of {} failed: {}", jobKey, index + 1, parts.size(),
                        exception.getMessage());
            }
            int done = index + 1;
            int failedSoFar = failed;
            update(jobKey, job -> withProgress(job, Status.RUNNING, done, failedSoFar));
        }
        Instant completedAt = clock.instant();
        if (failed == parts.size()) {
            JobError error = new JobError(errorCode(lastFailure), lastFailure.getMessage(), retryable(lastFailure));
            int failedTotal = failed;
            update(jobKey, job -> new InstrumentExtractionJob(job.jobKey(), Status.FAILED, job.textsTotal(),
                    job.textsTotal(), failedTotal, job.submittedAt(), completedAt, null, error));
            LOGGER.info("Instrument extraction job failed jobKey={} code={}", jobKey, error.code());
            return;
        }
        var result = new InstrumentExtractionResult(UUID.randomUUID().toString(), "COMPLETED",
                List.copyOf(instruments.values()), discarded);
        int failedTotal = failed;
        update(jobKey, job -> new InstrumentExtractionJob(job.jobKey(), Status.COMPLETED, job.textsTotal(),
                job.textsTotal(), failedTotal, job.submittedAt(), completedAt, result, null));
        LOGGER.info("Instrument extraction job completed jobKey={} instruments={} discarded={} failedTexts={}",
                jobKey, instruments.size(), discarded, failed);
    }

    private void update(String jobKey, java.util.function.UnaryOperator<InstrumentExtractionJob> change) {
        jobs.computeIfPresent(jobKey, (key, job) -> change.apply(job));
    }

    private static InstrumentExtractionJob withProgress(InstrumentExtractionJob job, Status status, int done,
                                                        int failed) {
        return new InstrumentExtractionJob(job.jobKey(), status, job.textsTotal(), done, failed, job.submittedAt(),
                null, null, null);
    }

    private static String identity(ExtractedInstrument instrument) {
        return instrument.isin() != null ? instrument.isin() : instrument.ticker() + "@" + instrument.market();
    }

    private static String errorCode(RuntimeException failure) {
        if (failure instanceof AiProviderTimeoutException) return "AI_TIMEOUT";
        if (failure instanceof AiProviderUnavailableException) return "AI_UNAVAILABLE";
        return "AI_FAILED";
    }

    private static boolean retryable(RuntimeException failure) {
        return failure instanceof AiProviderTimeoutException || failure instanceof AiProviderUnavailableException;
    }

    private void evictExpired() {
        Instant oldest = clock.instant().minus(properties.jobRetention());
        jobs.values().removeIf(job -> job.completedAt() != null && job.completedAt().isBefore(oldest));
    }

    /** Jobs still queued or running when the service stops are lost; their callers submit them again. */
    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }

    List<InstrumentExtractionJob> jobs() {
        return new ArrayList<>(jobs.values());
    }
}
