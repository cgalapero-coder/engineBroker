package com.gtech.automaticbroker.enginebroker.domain.entity;

/**
 * Instrument mentioned by a source. {@code evidence} is a literal quote of the supplied text that names it.
 * {@code isin}, {@code ticker} and {@code market} may be null; at least one of isin or ticker is present
 * once normalized.
 */
public record ExtractedInstrument(
        String name,
        String isin,
        String ticker,
        String market,
        String category,
        String evidence) {
}
