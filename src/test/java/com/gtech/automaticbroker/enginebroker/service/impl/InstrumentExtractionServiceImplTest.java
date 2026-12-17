package com.gtech.automaticbroker.enginebroker.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gtech.automaticbroker.enginebroker.domain.entity.ExtractedInstrument;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionAiResponse;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchAiRequest;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionAiProvider;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidResearchRequestException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.ByteArrayResource;
import tools.jackson.databind.json.JsonMapper;

class InstrumentExtractionServiceImplTest {
    private final InstrumentExtractionAiProvider aiProvider = mock(InstrumentExtractionAiProvider.class);
    private final JsonMapper objectMapper = JsonMapper.builder().build();
    private final InstrumentExtractionServiceImpl service = new InstrumentExtractionServiceImpl(aiProvider,
            new InstrumentExtractionNormalizer(), objectMapper, new ByteArrayResource("system".getBytes()));

    @Test
    void sendsTheSourceTextAsDataAndReturnsVerifiedInstruments() {
        when(aiProvider.extract(any())).thenReturn(new InstrumentExtractionAiResponse(List.of(
                new ExtractedInstrument("Apple", null, "AAPL", "NASDAQ", "EQUITY", "NASDAQ: AAPL"),
                new ExtractedInstrument("Ghost", null, "GHST", null, "EQUITY", "GHST rallies"))));
        var request = new InstrumentExtractionRequest("https://example.org/a", "Apple (NASDAQ: AAPL) report",
                List.of("Some text"));

        var result = service.extract(request);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.extractionId()).isNotBlank();
        assertThat(result.instruments()).extracting(ExtractedInstrument::ticker).containsExactly("AAPL");
        assertThat(result.discardedCount()).isEqualTo(1);
        ArgumentCaptor<ResearchAiRequest> prompt = ArgumentCaptor.forClass(ResearchAiRequest.class);
        verify(aiProvider).extract(prompt.capture());
        assertThat(prompt.getValue().systemPrompt()).isEqualTo("system");
        var input = objectMapper.readTree(prompt.getValue().userPrompt());
        assertThat(input.path("url").asString()).isEqualTo("https://example.org/a");
        assertThat(input.path("texts").get(0).asString()).isEqualTo("Some text");
    }

    @Test
    void rejectsRequestsWithoutAnyText() {
        assertThatThrownBy(() -> service.extract(new InstrumentExtractionRequest("https://example.org", " ", List.of())))
                .isInstanceOf(InvalidResearchRequestException.class);
    }
}
