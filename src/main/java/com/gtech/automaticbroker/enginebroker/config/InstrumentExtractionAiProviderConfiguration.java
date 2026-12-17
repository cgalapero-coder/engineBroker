package com.gtech.automaticbroker.enginebroker.config;

import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionAiProvider;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/** Selects the instrument extraction implementation of the AI provider configured for research. */
@Configuration
@EnableConfigurationProperties(AiProviderProperties.class)
public class InstrumentExtractionAiProviderConfiguration {

    @Bean
    @Primary
    InstrumentExtractionAiProvider selectedInstrumentExtractionAiProvider(
            @Qualifier("instrumentExtractionAiProviderImplementation") List<InstrumentExtractionAiProvider> providers,
            AiProviderProperties properties) {
        return providers.stream()
                .filter(provider -> provider.providerName().equalsIgnoreCase(properties.provider()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Configured AI provider '%s' has no instrument extraction implementation. Available: %s"
                                .formatted(properties.provider(), providers.stream()
                                        .map(InstrumentExtractionAiProvider::providerName)
                                        .sorted()
                                        .toList())));
    }
}
