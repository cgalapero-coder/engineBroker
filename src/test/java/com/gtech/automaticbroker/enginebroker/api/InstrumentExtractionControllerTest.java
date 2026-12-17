package com.gtech.automaticbroker.enginebroker.api;

import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionJob;
import com.gtech.automaticbroker.enginebroker.service.impl.InstrumentExtractionJobService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gtech.automaticbroker.enginebroker.domain.entity.ExtractedInstrument;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionResult;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionService;
import com.gtech.automaticbroker.enginebroker.util.exception.AiProviderUnavailableException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class InstrumentExtractionControllerTest {
    private final InstrumentExtractionService service = mock(InstrumentExtractionService.class);
    private final InstrumentExtractionJobService jobs = mock(InstrumentExtractionJobService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new InstrumentExtractionController(service, jobs))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void returnsTheExtractionResult() throws Exception {
        when(service.extract(any())).thenReturn(new InstrumentExtractionResult("x-1", "COMPLETED",
                List.of(new ExtractedInstrument("Apple", null, "AAPL", "NASDAQ", "EQUITY", "NASDAQ: AAPL")), 0));

        mockMvc.perform(post("/api/v1/instrument-extraction").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.org\",\"title\":\"t\",\"texts\":[\"NASDAQ: AAPL\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extractionId").value("x-1"))
                .andExpect(jsonPath("$.instruments[0].ticker").value("AAPL"))
                .andExpect(jsonPath("$.instruments[0].isin").isEmpty());
    }

    @Test
    void validatesTheRequestAndMapsProviderFailures() throws Exception {
        mockMvc.perform(post("/api/v1/instrument-extraction").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"\",\"texts\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        when(service.extract(any())).thenThrow(new AiProviderUnavailableException("down", null));
        mockMvc.perform(post("/api/v1/instrument-extraction").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.org\",\"title\":\"t\",\"texts\":[]}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_PROVIDER_UNAVAILABLE"));
    }

    @Test
    void submitsJobsAndReportsTheirState() throws Exception {
        var running = new InstrumentExtractionJob("source:1", InstrumentExtractionJob.Status.RUNNING, 3, 1, 0,
                java.time.Instant.parse("2026-12-17T20:00:00Z"), null, null, null);
        org.mockito.Mockito.when(jobs.submit(org.mockito.ArgumentMatchers.eq("source:1"),
                org.mockito.ArgumentMatchers.any())).thenReturn(running);
        org.mockito.Mockito.when(jobs.find("source:1")).thenReturn(java.util.Optional.of(running));
        org.mockito.Mockito.when(jobs.find("missing")).thenReturn(java.util.Optional.empty());

        mockMvc.perform(post("/api/v1/instrument-extraction/jobs").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"jobKey":"source:1","extraction":{"url":"https://example.org","title":"t",
                                 "texts":["a"]}}"""))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.textsDone").value(1));
        mockMvc.perform(post("/api/v1/instrument-extraction/jobs").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jobKey\":\"bad key!\",\"extraction\":{\"url\":\"u\",\"texts\":[]}}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/instrument-extraction/jobs/source:1"))
                .andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/instrument-extraction/jobs/missing"))
                .andExpect(status().isNotFound());
    }
}
