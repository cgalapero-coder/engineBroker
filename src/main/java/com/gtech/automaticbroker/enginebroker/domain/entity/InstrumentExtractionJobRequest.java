package com.gtech.automaticbroker.enginebroker.domain.entity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Submits an extraction identified by {@code jobKey}: submitting the same key again returns the existing job,
 * so a caller can poll with the same request it used to start it.
 */
public record InstrumentExtractionJobRequest(
        @NotBlank @Size(max = 200) @Pattern(regexp = "[A-Za-z0-9:._\\-]+") String jobKey,
        @NotNull @Valid InstrumentExtractionRequest extraction) {
}
