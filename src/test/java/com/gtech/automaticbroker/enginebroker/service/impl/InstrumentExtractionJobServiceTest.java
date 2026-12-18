package com.gtech.automaticbroker.enginebroker.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gtech.automaticbroker.enginebroker.config.InstrumentExtractionProperties;
import com.gtech.automaticbroker.enginebroker.domain.entity.ExtractedInstrument;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionJob.Status;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionResult;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionService;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderTimeoutException;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderUnavailableException;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidResearchRequestException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class InstrumentExtractionJobServiceTest {
    private static final ExtractedInstrument APPLE =
            new ExtractedInstrument("Apple", null, "AAPL", "NASDAQ", "EQUITY", "NASDAQ: AAPL");
    private static final ExtractedInstrument SAP =
            new ExtractedInstrument("SAP", null, "SAP", "XETRA", "EQUITY", "XETRA: SAP");

    private final InstrumentExtractionService extraction = mock(InstrumentExtractionService.class);
    private final ManualExecutor executor = new ManualExecutor();
    private final InstrumentExtractionJobService service = new InstrumentExtractionJobService(extraction,
            new InstrumentExtractionProperties(8192, 1, 1, Duration.ofHours(1), 100, 4096), new AiCallGate(1),
            Clock.fixed(Instant.parse("2026-12-17T20:00:00Z"), ZoneOffset.UTC), executor);

    @Test
    void extractsEachTextSeparatelyAndMergesTheInstruments() {
        when(extraction.extract(any()))
                .thenReturn(new InstrumentExtractionResult("a", "COMPLETED", List.of(APPLE), 1))
                .thenThrow(new AiProviderTimeoutException("slow", null))
                .thenReturn(new InstrumentExtractionResult("b", "COMPLETED", List.of(APPLE, SAP), 0));

        var queued = service.submit("source:1", request("one", "two", "three"));
        assertThat(queued.status()).isEqualTo(Status.QUEUED);
        assertThat(service.submit("source:1", request("ignored"))).isSameAs(queued);

        executor.runAll();

        var job = service.find("source:1").orElseThrow();
        assertThat(job.status()).isEqualTo(Status.COMPLETED);
        assertThat(job.textsDone()).isEqualTo(3);
        assertThat(job.failedTexts()).isEqualTo(1);
        assertThat(job.result().instruments()).containsExactly(APPLE, SAP);
        assertThat(job.result().discardedCount()).isEqualTo(1);
        verify(extraction, times(3)).extract(any());
    }

    @Test
    void failsRetryablyWhenEveryTextFails() {
        when(extraction.extract(any())).thenThrow(new AiProviderUnavailableException("down", null));

        service.submit("source:2", request("one"));
        executor.runAll();

        var job = service.find("source:2").orElseThrow();
        assertThat(job.status()).isEqualTo(Status.FAILED);
        assertThat(job.error().code()).isEqualTo("AI_UNAVAILABLE");
        assertThat(job.error().retryable()).isTrue();
    }

    @Test
    void rejectsEmptyRequestsAndJobsBeyondTheQueue() {
        assertThatThrownBy(() -> service.submit("k", new InstrumentExtractionRequest("u", null, List.of())))
                .isInstanceOf(InvalidResearchRequestException.class);

        executor.rejectNext = true;
        assertThatThrownBy(() -> service.submit("source:3", request("one")))
                .isInstanceOf(AiProviderUnavailableException.class);
        assertThat(service.find("source:3")).isEmpty();
    }

    private static InstrumentExtractionRequest request(String... texts) {
        return new InstrumentExtractionRequest("https://example.org", "title", List.of(texts));
    }

    /** Runs submitted jobs when the test asks, so their progress can be observed step by step. */
    private static final class ManualExecutor extends AbstractExecutorService {
        private final List<Runnable> tasks = new ArrayList<>();
        private boolean rejectNext;

        @Override
        public void execute(Runnable command) {
            if (rejectNext) {
                rejectNext = false;
                throw new RejectedExecutionException("full");
            }
            tasks.add(command);
        }

        void runAll() {
            new ArrayList<>(tasks).forEach(Runnable::run);
            tasks.clear();
        }

        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return List.of(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
    }
}
