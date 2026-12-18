package com.gtech.automaticbroker.enginebroker.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchEvidence;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.SuppliedEvidence;
import java.util.List;
import org.junit.jupiter.api.Test;

class RequestEvidenceResearchSourceAdapterTest {

    @Test
    void suppliedEvidenceBecomesVerifiedEvidenceOfTheRequestedInstrument() {
        var request = new ResearchRequest("BME", "BBVA", "objective", null, null, true, List.of(
                new SuppliedEvidence("analytics:calc-1", "analyticsEngine", "STATISTIC", "0.30074", "RATIO", null,
                        "2026-12-17", "annualizedVolatility")));

        List<ResearchEvidence> evidence = new RequestEvidenceResearchSourceAdapter().collect(request);

        assertThat(evidence).containsExactly(new ResearchEvidence("analytics:calc-1", "analyticsEngine", "BME",
                "BBVA", "STATISTIC", "0.30074", "RATIO", null, "2026-12-17", "annualizedVolatility", true));
        assertThat(new RequestEvidenceResearchSourceAdapter().collect(
                new ResearchRequest("BME", "BBVA", "objective", null, null, true))).isEmpty();
    }
}
