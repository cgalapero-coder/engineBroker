package com.gtech.automaticbroker.enginebroker.domain.entity;

import java.time.Instant;

/**
 * State of an asynchronous extraction. {@code result} is set once COMPLETED; {@code error} once FAILED.
 * {@code failedTexts} counts texts whose AI call failed; a job with some failed texts still completes.
 */
public record InstrumentExtractionJob(
        String jobKey,
        Status status,
        int textsTotal,
        int textsDone,
        int failedTexts,
        Instant submittedAt,
        Instant completedAt,
        InstrumentExtractionResult result,
        JobError error) {

    public enum Status { QUEUED, RUNNING, COMPLETED, FAILED }

    public record JobError(String code, String message, boolean retryable) {
    }
}
