package com.gtech.automaticbroker.enginebroker.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Asynchronous research jobs.
 *
 * @param concurrency   researches run at the same time (a local model serves one call at a time)
 * @param maxQueuedJobs jobs waiting to start; more are rejected until the queue drains
 * @param jobRetention  how long a finished job can still be read
 */
@ConfigurationProperties("app.research-jobs")
public record ResearchJobProperties(
        @DefaultValue("1") int concurrency,
        @DefaultValue("100") int maxQueuedJobs,
        @DefaultValue("24h") Duration jobRetention) {

    public ResearchJobProperties {
        if (concurrency < 1 || maxQueuedJobs < 1 || jobRetention.isZero() || jobRetention.isNegative()) {
            throw new IllegalArgumentException("Invalid app.research-jobs settings");
        }
    }
}
