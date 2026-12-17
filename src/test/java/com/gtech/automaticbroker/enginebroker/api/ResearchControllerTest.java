package com.gtech.automaticbroker.enginebroker.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchJob;
import com.gtech.automaticbroker.enginebroker.service.InvestmentResearchService;
import com.gtech.automaticbroker.enginebroker.service.impl.ResearchJobService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ResearchControllerTest {
    private final ResearchJobService jobs = mock(ResearchJobService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
            new ResearchController(mock(InvestmentResearchService.class), jobs))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void submitsResearchJobsAndReportsTheirState() throws Exception {
        var running = new ResearchJob("analysis:1", ResearchJob.Status.RUNNING,
                Instant.parse("2026-12-17T20:00:00Z"), null, null, null);
        when(jobs.submit(eq("analysis:1"), any())).thenReturn(running);
        when(jobs.find("analysis:1")).thenReturn(Optional.of(running));
        when(jobs.find("missing")).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/v1/research/jobs").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobKey":"analysis:1","research":{"market":"NASDAQ","instrument":"AAPL",
                         "objective":"o","simulation":true}}"""))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RUNNING"));
        mockMvc.perform(post("/api/v1/research/jobs").contentType(MediaType.APPLICATION_JSON).content("""
                        {"jobKey":"analysis:1","research":{"market":"NASDAQ","instrument":"AAPL",
                         "objective":"o","simulation":false}}"""))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/research/jobs/analysis:1")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/research/jobs/missing")).andExpect(status().isNotFound());
    }
}
