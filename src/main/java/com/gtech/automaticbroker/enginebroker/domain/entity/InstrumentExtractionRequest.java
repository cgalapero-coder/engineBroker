package com.gtech.automaticbroker.enginebroker.domain.entity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Text of one discovered source from which instruments must be identified. */
public record InstrumentExtractionRequest(
        @NotBlank @Size(max = 2048) String url,
        @Size(max = 500) String title,
        @NotNull @Size(max = 20) List<@NotBlank @Size(max = 4000) String> texts) {
}
