package com.gtech.automaticbroker.enginebroker.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Instrument extraction jobs: each text of a job is a separate AI call, so a long page never has to fit in one
 * AI timeout.
 *
 * @param numCtx               context window requested from Ollama, in tokens (prompt plus answer)
 * @param concurrency          jobs processed at the same time (a local model serves one call at a time)
 * @param maxQueuedJobs        jobs waiting to start; more are rejected until the queue drains
 * @param jobRetention         how long a finished job can still be read
 * @param maxInstrumentsPerJob instruments kept from one job after merging its texts
 * @param numPredict           most tokens one AI call may generate; stops a call that loops without ending
 */
@ConfigurationProperties("app.instrument-extraction")
public record InstrumentExtractionProperties(
        @DefaultValue("16384") int numCtx,
        @DefaultValue("1") int concurrency,
        @DefaultValue("200") int maxQueuedJobs,
        @DefaultValue("24h") Duration jobRetention,
        @DefaultValue("1000") int maxInstrumentsPerJob,
        @DefaultValue("4096") int numPredict) {

    public InstrumentExtractionProperties {
        if (numCtx < 2048 || concurrency < 1 || maxQueuedJobs < 1 || maxInstrumentsPerJob < 1 || numPredict < 256
                || jobRetention.isZero() || jobRetention.isNegative()) {
            throw new IllegalArgumentException("Invalid app.instrument-extraction settings");
        }
    }
}
