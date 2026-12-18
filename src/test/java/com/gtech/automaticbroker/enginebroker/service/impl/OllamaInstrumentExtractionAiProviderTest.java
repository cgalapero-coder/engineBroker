package com.gtech.automaticbroker.enginebroker.service.impl;

import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.ollama.api.ThinkOption;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.gtech.automaticbroker.enginebroker.config.ResearchProperties;
import com.gtech.automaticbroker.enginebroker.config.InstrumentExtractionProperties;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchAiRequest;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidAiResponseException;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import tools.jackson.databind.json.JsonMapper;

class OllamaInstrumentExtractionAiProviderTest {

    @Test
    void parsesTheStructuredExtractionResponse() {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var provider = provider(executor, """
                    {"instruments":[{"name":"Apple","isin":null,"ticker":"AAPL","market":"NASDAQ",
                     "category":"EQUITY","evidence":"NASDAQ: AAPL"}]}
                    """);

            var response = provider.extract(new ResearchAiRequest("system", "user"));

            assertThat(provider.providerName()).isEqualTo("ollama");
            assertThat(response.instruments()).singleElement()
                    .satisfies(instrument -> assertThat(instrument.ticker()).isEqualTo("AAPL"));
        }
    }

    @Test
    void rejectsResponsesThatAreNotExtractionJson() {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var provider = provider(executor, "not-json");

            assertThatThrownBy(() -> provider.extract(new ResearchAiRequest("system", "user")))
                    .isInstanceOf(InvalidAiResponseException.class);
        }
    }

    @Test
    void limitsContextAndOutputAndDisablesThinking() throws Exception {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            provider(executor, "{\"instruments\":[]}").extract(new ResearchAiRequest("system", "user"));

            ArgumentCaptor<OllamaChatOptions.Builder> captor = ArgumentCaptor.forClass(OllamaChatOptions.Builder.class);
            verify(requestSpec).options(captor.capture());
            OllamaChatOptions options = captor.getValue().build();
            assertThat(options.getNumCtx()).isEqualTo(8192);
            assertThat(options.getNumPredict()).isEqualTo(4096);
            assertThat(options.getThinkOption()).isEqualTo(ThinkOption.ThinkBoolean.DISABLED);
        }
    }

    private ChatClient.ChatClientRequestSpec requestSpec;

    private OllamaInstrumentExtractionAiProvider provider(ExecutorService executor, String content) {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec responseSpec = mock(ChatClient.CallResponseSpec.class);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.options(any())).thenReturn(requestSpec);
        when(requestSpec.system("system")).thenReturn(requestSpec);
        when(requestSpec.user("user")).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(responseSpec);
        when(responseSpec.content()).thenReturn(content);
        return new OllamaInstrumentExtractionAiProvider(builder, JsonMapper.builder().build(), executor,
                new ResearchProperties(Duration.ofSeconds(1), 16384, 2048),
                new InstrumentExtractionProperties(8192, 1, 10, Duration.ofHours(1), 100, 4096));
    }
}
