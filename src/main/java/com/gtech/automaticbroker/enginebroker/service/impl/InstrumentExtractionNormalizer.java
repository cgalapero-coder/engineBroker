package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.domain.entity.ExtractedInstrument;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionAiResponse;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.util.exception.InvalidAiResponseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Keeps only extracted instruments that can be verified against the supplied text, so identifiers invented
 * by the model are discarded: the evidence must be a literal quote, the identifier must appear in it and an
 * ISIN must have a valid check digit.
 */
@Component
public class InstrumentExtractionNormalizer {

    static final int MAX_INSTRUMENTS = 50;
    private static final Set<String> CATEGORIES = Set.of(
            "EQUITY", "ETF", "FUND", "BOND", "INDEX", "COMMODITY", "DERIVATIVE", "CURRENCY", "CRYPTO", "OTHER");
    private static final Pattern ISIN = Pattern.compile("[A-Z]{2}[A-Z0-9]{9}[0-9]");
    private static final Pattern TICKER = Pattern.compile("[A-Z0-9][A-Z0-9.\\-]{0,11}");
    private static final Pattern MARKET = Pattern.compile("[A-Z0-9][A-Z0-9 ._\\-]{0,49}");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    public Normalized normalize(InstrumentExtractionAiResponse response, InstrumentExtractionRequest request) {
        if (response == null || response.instruments() == null) {
            throw new InvalidAiResponseException("AI response is missing the instruments list");
        }
        List<String> sourceTexts = new ArrayList<>();
        if (request.title() != null) sourceTexts.add(comparable(request.title()));
        request.texts().forEach(text -> sourceTexts.add(comparable(text)));

        List<ExtractedInstrument> accepted = new ArrayList<>();
        Set<String> identities = new HashSet<>();
        int discarded = 0;
        for (ExtractedInstrument candidate : response.instruments()) {
            ExtractedInstrument verified = verify(candidate, sourceTexts);
            if (verified == null || accepted.size() >= MAX_INSTRUMENTS) {
                discarded++;
                continue;
            }
            String identity = verified.isin() != null ? verified.isin() : verified.ticker() + "@" + verified.market();
            if (identities.add(identity)) accepted.add(verified);
        }
        return new Normalized(List.copyOf(accepted), discarded);
    }

    private ExtractedInstrument verify(ExtractedInstrument candidate, List<String> sourceTexts) {
        if (candidate == null || isBlank(candidate.name()) || isBlank(candidate.evidence())
                || candidate.category() == null || !CATEGORIES.contains(candidate.category())) {
            return null;
        }
        String isin = upper(candidate.isin());
        String ticker = upper(candidate.ticker());
        String market = upper(candidate.market());
        if (isin == null && ticker == null) return null;
        if (isin != null && (!ISIN.matcher(isin).matches() || !hasValidIsinCheckDigit(isin))) return null;
        if (ticker != null && !TICKER.matcher(ticker).matches()) return null;
        if (market != null && !MARKET.matcher(market).matches()) market = null;

        String evidence = comparable(candidate.evidence());
        if (sourceTexts.stream().noneMatch(text -> text.contains(evidence))) return null;
        if (isin != null && !evidence.contains(isin.toLowerCase(Locale.ROOT))) return null;
        if (ticker != null && !containsToken(evidence, ticker.toLowerCase(Locale.ROOT))) return null;

        return new ExtractedInstrument(candidate.name().trim(), isin, ticker, market, candidate.category(),
                candidate.evidence().trim());
    }

    /** ISIN check digit: letters become numbers (A=10..Z=35), then Luhn over the resulting digits. */
    static boolean hasValidIsinCheckDigit(String isin) {
        StringBuilder digits = new StringBuilder();
        for (char character : isin.toCharArray()) {
            digits.append(Character.isDigit(character) ? String.valueOf(character)
                    : String.valueOf(character - 'A' + 10));
        }
        int sum = 0;
        boolean doubleIt = false;
        for (int index = digits.length() - 1; index >= 0; index--) {
            int digit = digits.charAt(index) - '0';
            if (doubleIt) {
                digit *= 2;
                if (digit > 9) digit -= 9;
            }
            sum += digit;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }

    private static boolean containsToken(String text, String token) {
        return Pattern.compile("(?<![a-z0-9])" + Pattern.quote(token) + "(?![a-z0-9])").matcher(text).find();
    }

    private static String comparable(String text) {
        return WHITESPACE.matcher(text.trim()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    private static String upper(String value) {
        return isBlank(value) ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record Normalized(List<ExtractedInstrument> instruments, int discardedCount) {
    }
}
