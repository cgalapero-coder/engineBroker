package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionResult;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchAiRequest;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionAiProvider;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionService;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidResearchRequestException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Identifies instruments mentioned by a source text. Stateless: nothing is persisted. */
@Service
public class InstrumentExtractionServiceImpl implements InstrumentExtractionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(InstrumentExtractionServiceImpl.class);

    private final InstrumentExtractionAiProvider aiProvider;
    private final InstrumentExtractionNormalizer normalizer;
    private final ObjectMapper objectMapper;
    private final String systemPrompt;

    public InstrumentExtractionServiceImpl(
            InstrumentExtractionAiProvider aiProvider,
            InstrumentExtractionNormalizer normalizer,
            ObjectMapper objectMapper,
            @Value("classpath:prompts/instrument-extraction-system.md") Resource systemPromptResource) {
        this.aiProvider = aiProvider;
        this.normalizer = normalizer;
        this.objectMapper = objectMapper;
        this.systemPrompt = readPrompt(systemPromptResource);
    }

    @Override
    public InstrumentExtractionResult extract(InstrumentExtractionRequest request) {
        boolean hasTitle = request.title() != null && !request.title().isBlank();
        if (!hasTitle && request.texts().isEmpty()) {
            throw new InvalidResearchRequestException("Instrument extraction requires a title or at least one text");
        }
        String extractionId = UUID.randomUUID().toString();
        String userPrompt;
        try {
            userPrompt = objectMapper.writeValueAsString(
                    new ExtractionInput(request.url(), request.title(), request.texts()));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Extraction input could not be serialized", exception);
        }
        var normalized = normalizer.normalize(
                aiProvider.extract(new ResearchAiRequest(systemPrompt, userPrompt)), request);
        LOGGER.info("Instrument extraction completed extractionId={} instruments={} discarded={}",
                extractionId, normalized.instruments().size(), normalized.discardedCount());
        return new InstrumentExtractionResult(extractionId, "COMPLETED", normalized.instruments(),
                normalized.discardedCount());
    }

    private static String readPrompt(Resource resource) {
        try (var input = resource.getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Instrument extraction system prompt could not be loaded", exception);
        }
    }

    private record ExtractionInput(String url, String title, List<String> texts) {
    }
}
