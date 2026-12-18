package com.gtech.automaticbroker.enginebroker.service.impl;

import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchEvidence;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchRequest;
import com.gtech.automaticbroker.enginebroker.service.ResearchSourceAdapter;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * The research evidence is what the caller supplies with the request. engineBroker has no market data source of its
 * own: the caller (BI) gathers statistics and sources from the services that own them.
 */
@Component
public class RequestEvidenceResearchSourceAdapter implements ResearchSourceAdapter {

    @Override
    public List<ResearchEvidence> collect(ResearchRequest request) {
        return request.evidence().stream()
                .map(item -> new ResearchEvidence(item.sourceId(), item.sourceName(), request.market(),
                        request.instrument(), item.dataType(), item.value(), item.unit(), item.currency(),
                        item.observedAt(), item.description(), true))
                .toList();
    }
}
