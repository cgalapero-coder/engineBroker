package com.gtech.automaticbroker.enginebroker.api;

import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionJob;
import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionJobRequest;
import com.gtech.automaticbroker.enginebroker.service.impl.InstrumentExtractionJobService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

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
    private final InstrumentExtractionJobService jobService;

    public InstrumentExtractionController(InstrumentExtractionService extractionService,
                                          InstrumentExtractionJobService jobService) {
        this.extractionService = extractionService;
        this.jobService = jobService;
    }

    /** Starts an extraction, or returns the state of the one already started with this key. */
    @PostMapping("/jobs")
    public ResponseEntity<InstrumentExtractionJob> submit(@Valid @RequestBody InstrumentExtractionJobRequest request) {
        InstrumentExtractionJob job = jobService.submit(request.jobKey(), request.extraction());
        boolean finished = job.status() == InstrumentExtractionJob.Status.COMPLETED
                || job.status() == InstrumentExtractionJob.Status.FAILED;
        return ResponseEntity.status(finished ? HttpStatus.OK : HttpStatus.ACCEPTED).body(job);
    }

    @GetMapping("/jobs/{jobKey}")
    public ResponseEntity<InstrumentExtractionJob> job(@PathVariable String jobKey) {
        return jobService.find(jobKey).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<InstrumentExtractionResult> extract(@Valid @RequestBody InstrumentExtractionRequest request) {
        return ResponseEntity.ok(extractionService.extract(request));
    }
}
