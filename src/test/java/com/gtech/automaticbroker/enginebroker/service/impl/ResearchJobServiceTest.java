package com.gtech.automaticbroker.enginebroker.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gtech.automaticbroker.enginebroker.config.ResearchJobProperties;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchJob.Status;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchResult;
import com.gtech.automaticbroker.enginebroker.service.InvestmentResearchService;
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

class ResearchJobServiceTest {
    private static final ResearchRequest REQUEST = new ResearchRequest("NASDAQ", "AAPL", "objective", null, null,
            true);
    private static final ResearchResult RESULT = new ResearchResult("e-1", "COMPLETED", "summary", List.of(),
            List.of(), List.of(), true, true, false, 0);

    private final InvestmentResearchService research = mock(InvestmentResearchService.class);
    private final ManualExecutor executor = new ManualExecutor();
    private final ResearchJobService service = new ResearchJobService(research,
            new ResearchJobProperties(1, 1, Duration.ofHours(1)), new AiCallGate(1),
            Clock.fixed(Instant.parse("2026-12-17T20:00:00Z"), ZoneOffset.UTC), executor);

    @Test
    void runsTheResearchInTheBackgroundOncePerKey() {
        when(research.investigate(REQUEST)).thenReturn(RESULT);

        assertThat(service.submit("analysis:1", REQUEST).status()).isEqualTo(Status.QUEUED);
        assertThat(service.submit("analysis:1", REQUEST).status()).isEqualTo(Status.QUEUED);
        executor.runAll();

        var job = service.find("analysis:1").orElseThrow();
        assertThat(job.status()).isEqualTo(Status.COMPLETED);
        assertThat(job.result()).isEqualTo(RESULT);
        assertThat(job.completedAt()).isNotNull();
        verify(research, times(1)).investigate(any());
        assertThat(service.find("other")).isEmpty();
    }

    @Test
    void recordsFailuresWithTheirCodeAndWhetherTheyCanBeRetried() {
        when(research.investigate(any()))
                .thenThrow(new AiProviderTimeoutException("slow", null))
                .thenThrow(new InvalidResearchRequestException("bad"));

        service.submit("a", REQUEST);
        service.submit("b", REQUEST);
        executor.runAll();

        assertThat(service.find("a").orElseThrow().error().code()).isEqualTo("AI_TIMEOUT");
        assertThat(service.find("a").orElseThrow().error().retryable()).isTrue();
        assertThat(service.find("b").orElseThrow().error().code()).isEqualTo("INVALID_REQUEST");
        assertThat(service.find("b").orElseThrow().error().retryable()).isFalse();
    }

    @Test
    void rejectsJobsBeyondTheQueue() {
        executor.rejectNext = true;
        assertThatThrownBy(() -> service.submit("c", REQUEST)).isInstanceOf(AiProviderUnavailableException.class);
        assertThat(service.find("c")).isEmpty();
    }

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
