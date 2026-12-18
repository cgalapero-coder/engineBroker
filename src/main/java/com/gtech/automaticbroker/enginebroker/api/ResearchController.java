package com.gtech.automaticbroker.enginebroker.api;

import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchJob;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchJobRequest;
import com.gtech.automaticbroker.enginebroker.service.impl.ResearchJobService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchRequest;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchResult;
import com.gtech.automaticbroker.enginebroker.service.InvestmentResearchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/research")
public class ResearchController {

    private final InvestmentResearchService researchService;
    private final ResearchJobService jobService;

    public ResearchController(InvestmentResearchService researchService, ResearchJobService jobService) {
        this.researchService = researchService;
        this.jobService = jobService;
    }

    /** Starts a research, or returns the state of the one already started with this key. */
    @PostMapping("/jobs")
    public ResponseEntity<ResearchJob> submit(@Valid @RequestBody ResearchJobRequest request) {
        ResearchJob job = jobService.submit(request.jobKey(), request.research());
        boolean finished = job.status() == ResearchJob.Status.COMPLETED || job.status() == ResearchJob.Status.FAILED;
        return ResponseEntity.status(finished ? HttpStatus.OK : HttpStatus.ACCEPTED).body(job);
    }

    @GetMapping("/jobs/{jobKey}")
    public ResponseEntity<ResearchJob> job(@PathVariable String jobKey) {
        return jobService.find(jobKey).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<ResearchResult> research(@Valid @RequestBody ResearchRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(researchService.investigate(request));
    }
}
