package com.gtech.automaticbroker.enginebroker.api;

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
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new InstrumentExtractionController(service))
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
}
