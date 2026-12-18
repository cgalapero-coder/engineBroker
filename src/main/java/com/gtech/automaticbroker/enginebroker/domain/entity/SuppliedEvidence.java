package com.gtech.automaticbroker.enginebroker.domain.entity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * One verified datum sent by the caller with a research request. Conclusions cite it by {@code sourceId}.
 *
 * @param observedAt when the value was true (a price date, the moment a page was read), ISO-8601
 */
public record SuppliedEvidence(
        @NotBlank @Size(max = 200) String sourceId,
        @NotBlank @Size(max = 200) String sourceName,
        @NotBlank @Size(max = 100) String dataType,
        @NotBlank @Size(max = 1000) String value,
        @Size(max = 50) String unit,
        @Size(max = 10) String currency,
        @NotBlank @Size(max = 40) String observedAt,
        @Size(max = 500) String description) {
}
