package com.gtech.automaticbroker.enginebroker.domain.entity;

import java.time.Instant;

/** State of an asynchronous research. {@code result} is set once COMPLETED; {@code error} once FAILED. */
public record ResearchJob(
        String jobKey,
        Status status,
        Instant submittedAt,
        Instant completedAt,
        ResearchResult result,
        JobError error) {

    public enum Status { QUEUED, RUNNING, COMPLETED, FAILED }

    public record JobError(String code, String message, boolean retryable) {
    }
}
