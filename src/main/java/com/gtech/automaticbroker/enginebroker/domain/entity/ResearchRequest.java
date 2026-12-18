package com.gtech.automaticbroker.enginebroker.domain.entity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * @param evidence data the caller already verified (computed statistics, the pages where the instrument appears),
 *                 the only facts the research may state; empty when the caller has none
 */
public record ResearchRequest(
        @NotBlank @Size(max = 100) String market,
        @NotBlank @Size(max = 200) String instrument,
        @NotBlank @Size(max = 2000) String objective,
        @Size(max = 200) String userId,
        @Size(max = 100) String userRole,
        @NotNull @AssertTrue Boolean simulation,
        @Size(max = 40) List<@NotNull @Valid SuppliedEvidence> evidence) {

    public ResearchRequest {
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
    }

    public ResearchRequest(String market, String instrument, String objective, String userId, String userRole,
                           Boolean simulation) {
        this(market, instrument, objective, userId, userRole, simulation, List.of());
    }
}
