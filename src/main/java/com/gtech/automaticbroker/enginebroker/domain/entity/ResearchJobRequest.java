package com.gtech.automaticbroker.enginebroker.domain.entity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Submits a research identified by {@code jobKey}: the same key again returns the existing job. */
public record ResearchJobRequest(
        @NotBlank @Size(max = 200) @Pattern(regexp = "[A-Za-z0-9:._\\-]+") String jobKey,
        @NotNull @Valid ResearchRequest research) {
}
