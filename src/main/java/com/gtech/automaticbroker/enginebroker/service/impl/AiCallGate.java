package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderUnavailableException;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lets only {@code AI_MAX_CONCURRENT_CALLS} background AI calls run at once, across extraction and research jobs.
 * A local model serves one call at a time: without the gate a call would wait in the model's queue, and that wait
 * would count against its own AI timeout. Waiting here does not.
 */
@Component
public class AiCallGate {
    private final Semaphore permits;

    public AiCallGate(@Value("${app.ai-jobs.max-concurrent-calls:1}") int maxConcurrentCalls) {
        if (maxConcurrentCalls < 1) throw new IllegalArgumentException("max-concurrent-calls must be positive");
        this.permits = new Semaphore(maxConcurrentCalls, true);
    }

    public <T> T call(Supplier<T> aiCall) {
        try {
            permits.acquire();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderUnavailableException("Interrupted while waiting for the AI provider", exception);
        }
        try {
            return aiCall.get();
        } finally {
            permits.release();
        }
    }
}
