package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.config.ResearchJobProperties;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchJob;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchJob.JobError;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchJob.Status;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchResult;
import com.gtech.automaticbroker.enginebroker.service.InvestmentResearchService;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderTimeoutException;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderUnavailableException;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidResearchRequestException;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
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
 * Runs researches in the background so callers never wait for the model. Jobs live in memory: after a restart
 * a caller that asks for its key gets 404 and decides whether to submit again.
 */
@Service
public class ResearchJobService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ResearchJobService.class);

    private final InvestmentResearchService research;
    private final ResearchJobProperties properties;
    private final Clock clock;
    private final ExecutorService executor;
    private final AiCallGate gate;
    private final Map<String, ResearchJob> jobs = new ConcurrentHashMap<>();

    @Autowired
    public ResearchJobService(InvestmentResearchService research, ResearchJobProperties properties,
                              AiCallGate gate) {
        this(research, properties, gate, Clock.systemUTC(), new ThreadPoolExecutor(properties.concurrency(),
                properties.concurrency(), 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(properties.maxQueuedJobs()),
                Thread.ofPlatform().name("research-job-", 0).factory()));
    }

    ResearchJobService(InvestmentResearchService research, ResearchJobProperties properties, AiCallGate gate,
                       Clock clock, ExecutorService executor) {
        this.gate = gate;
        this.research = research;
        this.properties = properties;
        this.clock = clock;
        this.executor = executor;
    }

    /** Starts the research of this key, or returns it unchanged when it already exists. */
    public ResearchJob submit(String jobKey, ResearchRequest request) {
        evictExpired();
        ResearchJob queued = new ResearchJob(jobKey, Status.QUEUED, clock.instant(), null, null, null);
        ResearchJob existing = jobs.putIfAbsent(jobKey, queued);
        if (existing != null) return existing;
        try {
            executor.execute(() -> run(jobKey, request));
        } catch (RejectedExecutionException exception) {
            jobs.remove(jobKey);
            throw new AiProviderUnavailableException("Too many research jobs are waiting; try again later",
                    exception);
        }
        LOGGER.info("Research job queued jobKey={} instrument={}", jobKey, request.instrument());
        return queued;
    }

    public Optional<ResearchJob> find(String jobKey) {
        return Optional.ofNullable(jobs.get(jobKey));
    }

    private void run(String jobKey, ResearchRequest request) {
        jobs.computeIfPresent(jobKey, (key, job) -> new ResearchJob(key, Status.RUNNING, job.submittedAt(), null,
                null, null));
        ResearchJob finished;
        try {
            ResearchResult result = gate.call(() -> research.investigate(request));
            finished = new ResearchJob(jobKey, Status.COMPLETED, null, clock.instant(), result, null);
        } catch (RuntimeException exception) {
            LOGGER.warn("Research job {} failed: {}", jobKey, exception.getMessage());
            finished = new ResearchJob(jobKey, Status.FAILED, null, clock.instant(), null,
                    new JobError(errorCode(exception), String.valueOf(exception.getMessage()),
                            !(exception instanceof InvalidResearchRequestException)));
        }
        ResearchJob done = finished;
        jobs.computeIfPresent(jobKey, (key, job) -> new ResearchJob(key, done.status(), job.submittedAt(),
                done.completedAt(), done.result(), done.error()));
        LOGGER.info("Research job finished jobKey={} status={}", jobKey, done.status());
    }

    private static String errorCode(RuntimeException failure) {
        if (failure instanceof AiProviderTimeoutException) return "AI_TIMEOUT";
        if (failure instanceof AiProviderUnavailableException) return "AI_UNAVAILABLE";
        if (failure instanceof InvalidResearchRequestException) return "INVALID_REQUEST";
        return "RESEARCH_FAILED";
    }

    private void evictExpired() {
        Instant oldest = clock.instant().minus(properties.jobRetention());
        jobs.values().removeIf(job -> job.completedAt() != null && job.completedAt().isBefore(oldest));
    }

    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }
}
