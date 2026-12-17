package com.gtech.automaticbroker.enginebroker.service;

import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionAiResponse;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchAiRequest;

public interface InstrumentExtractionAiProvider {

    InstrumentExtractionAiResponse extract(ResearchAiRequest request);

    String providerName();
}
