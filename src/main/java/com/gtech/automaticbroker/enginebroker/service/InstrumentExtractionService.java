package com.gtech.automaticbroker.enginebroker.service;

import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionResult;

public interface InstrumentExtractionService {

    InstrumentExtractionResult extract(InstrumentExtractionRequest request);
}
