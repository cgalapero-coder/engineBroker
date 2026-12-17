package com.gtech.automaticbroker.enginebroker.domain.entity;

import java.util.List;

/**
 * @param discardedCount candidates returned by the AI provider that failed verification against the text
 */
public record InstrumentExtractionResult(
        String extractionId,
        String status,
        List<ExtractedInstrument> instruments,
        int discardedCount) {
}
