package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.config.ResearchProperties;
import com.gtech.automaticbroker.enginebroker.config.InstrumentExtractionProperties;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionAiResponse;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchAiRequest;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionAiProvider;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidAiResponseException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@Qualifier("instrumentExtractionAiProviderImplementation")
public class OllamaInstrumentExtractionAiProvider implements InstrumentExtractionAiProvider {

    static final String EXTRACTION_RESPONSE_SCHEMA = """
            {
              "type": "object",
              "properties": {
                "instruments": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "properties": {
                      "name": {"type": "string"},
                      "isin": {"type": ["string", "null"]},
                      "ticker": {"type": ["string", "null"]},
                      "market": {"type": ["string", "null"]},
                      "category": {
                        "type": "string",
                        "enum": ["EQUITY", "ETF", "FUND", "BOND", "INDEX", "COMMODITY", "DERIVATIVE",
                                 "CURRENCY", "CRYPTO", "OTHER"]
                      },
                      "evidence": {"type": "string"}
                    },
                    "required": ["name", "isin", "ticker", "market", "category", "evidence"],
                    "additionalProperties": false
                  }
                }
              },
              "required": ["instruments"],
              "additionalProperties": false
            }
            """;

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final ExecutorService aiExecutor;
    private final InstrumentExtractionProperties extractionProperties;
    private final ResearchProperties properties;

    public OllamaInstrumentExtractionAiProvider(
            ChatClient.Builder chatClientBuilder,
            ObjectMapper objectMapper,
            ExecutorService aiExecutor,
            ResearchProperties properties,
            InstrumentExtractionProperties extractionProperties) {
        this.extractionProperties = extractionProperties;
        this.chatClient = chatClientBuilder.build();
        this.objectMapper = objectMapper;
        this.aiExecutor = aiExecutor;
        this.properties = properties;
    }

    @Override
    public String providerName() {
        return "ollama";
    }

    @Override
    public InstrumentExtractionAiResponse extract(ResearchAiRequest request) {
        Future<String> call = aiExecutor.submit(() -> chatClient.prompt()
                // Extraction is reading, not reasoning: thinking would multiply the time per call.
                .options(OllamaChatOptions.builder().outputSchema(EXTRACTION_RESPONSE_SCHEMA).disableThinking()
                        .numCtx(extractionProperties.numCtx())
                        .numPredict(extractionProperties.numPredict()))
                .system(request.systemPrompt())
                .user(request.userPrompt())
                .call()
                .content());
        String content = OllamaCalls.await(call, properties.aiTimeout());
        try {
            return objectMapper.readValue(content, InstrumentExtractionAiResponse.class);
        } catch (JacksonException exception) {
            throw new InvalidAiResponseException("AI provider response was not valid extraction JSON", exception);
        }
    }
}
