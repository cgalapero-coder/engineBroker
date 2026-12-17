package com.gtech.automaticbroker.enginebroker.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gtech.automaticbroker.enginebroker.domain.entity.ExtractedInstrument;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionAiResponse;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidAiResponseException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class InstrumentExtractionNormalizerTest {
    private static final InstrumentExtractionRequest REQUEST = new InstrumentExtractionRequest(
            "https://example.org/markets", "Apple shares rise",
            List.of("Apple Inc. (NASDAQ: AAPL), ISIN US0378331005, closed higher.",
                    "Siemens   AG (XETRA: SIE) was flat."));

    private final InstrumentExtractionNormalizer normalizer = new InstrumentExtractionNormalizer();

    @Test
    void keepsInstrumentsWhoseEvidenceAndIdentifiersAppearLiterallyInTheText() {
        var result = normalizer.normalize(response(
                instrument(" Apple Inc. ", "us0378331005", "aapl", "nasdaq", "EQUITY",
                        "Apple Inc. (NASDAQ: AAPL), ISIN US0378331005"),
                instrument("Siemens", null, "SIE", "XETRA", "EQUITY", "siemens ag (xetra: sie)")), REQUEST);

        assertThat(result.discardedCount()).isZero();
        assertThat(result.instruments()).containsExactly(
                new ExtractedInstrument("Apple Inc.", "US0378331005", "AAPL", "NASDAQ", "EQUITY",
                        "Apple Inc. (NASDAQ: AAPL), ISIN US0378331005"),
                new ExtractedInstrument("Siemens", null, "SIE", "XETRA", "EQUITY", "siemens ag (xetra: sie)"));
    }

    @Test
    void discardsInventedOrUnverifiableCandidates() {
        var result = normalizer.normalize(response(
                // ISIN with a wrong check digit.
                instrument("Apple", "US0378331006", null, null, "EQUITY", "ISIN US0378331005"),
                // Evidence that is not in the text.
                instrument("Microsoft", null, "MSFT", "NASDAQ", "EQUITY", "Microsoft (NASDAQ: MSFT)"),
                // Identifier missing from its evidence.
                instrument("Apple", null, "AAPL", null, "EQUITY", "Apple shares rise"),
                // No identifier at all.
                instrument("Apple", null, null, null, "EQUITY", "Apple shares rise"),
                // Unknown category.
                instrument("Apple", null, "AAPL", null, "STOCK", "NASDAQ: AAPL"),
                // Ticker only as part of a longer word.
                instrument("Siemens", null, "SI", null, "EQUITY", "Siemens AG (XETRA: SIE)")), REQUEST);

        assertThat(result.instruments()).isEmpty();
        assertThat(result.discardedCount()).isEqualTo(6);
    }

    @Test
    void reportsEachInstrumentOnceAndCapsTheList() {
        var result = normalizer.normalize(response(
                instrument("Apple", "US0378331005", null, null, "EQUITY", "ISIN US0378331005"),
                instrument("Apple Inc", "US0378331005", "AAPL", "NASDAQ", "EQUITY",
                        "Apple Inc. (NASDAQ: AAPL), ISIN US0378331005")), REQUEST);
        assertThat(result.instruments()).hasSize(1);

        List<ExtractedInstrument> many = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        for (int index = 0; index < InstrumentExtractionNormalizer.MAX_INSTRUMENTS + 2; index++) {
            texts.add("ticker T" + index);
            many.add(instrument("Name " + index, null, "T" + index, null, "OTHER", "ticker T" + index));
        }
        var capped = normalizer.normalize(new InstrumentExtractionAiResponse(many),
                new InstrumentExtractionRequest("https://example.org", null, texts.subList(0, 20)));
        assertThat(capped.instruments()).hasSize(20);
    }

    @Test
    void validatesIsinCheckDigits() {
        assertThat(InstrumentExtractionNormalizer.hasValidIsinCheckDigit("US0378331005")).isTrue();
        assertThat(InstrumentExtractionNormalizer.hasValidIsinCheckDigit("DE0007236101")).isTrue();
        assertThat(InstrumentExtractionNormalizer.hasValidIsinCheckDigit("DE0007236102")).isFalse();
    }

    @Test
    void rejectsResponsesWithoutTheInstrumentsList() {
        assertThatThrownBy(() -> normalizer.normalize(new InstrumentExtractionAiResponse(null), REQUEST))
                .isInstanceOf(InvalidAiResponseException.class);
    }

    private static InstrumentExtractionAiResponse response(ExtractedInstrument... instruments) {
        return new InstrumentExtractionAiResponse(List.of(instruments));
    }

    private static ExtractedInstrument instrument(String name, String isin, String ticker, String market,
                                                  String category, String evidence) {
        return new ExtractedInstrument(name, isin, ticker, market, category, evidence);
    }
}
