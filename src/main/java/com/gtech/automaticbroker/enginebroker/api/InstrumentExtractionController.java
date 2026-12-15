package com.gtech.automaticbroker.enginebroker.api;

import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionResult;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/instrument-extraction")
public class InstrumentExtractionController {

    private final InstrumentExtractionService extractionService;

    public InstrumentExtractionController(InstrumentExtractionService extractionService) {
        this.extractionService = extractionService;
    }

    @PostMapping
    public ResponseEntity<InstrumentExtractionResult> extract(@Valid @RequestBody InstrumentExtractionRequest request) {
        return ResponseEntity.ok(extractionService.extract(request));
    }
}
