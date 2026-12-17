package com.gtech.automaticbroker.enginebroker.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.gtech.automaticbroker.enginebroker.domain.entity.InstrumentExtractionAiResponse;
import com.gtech.automaticbroker.enginebroker.domain.entity.ResearchAiRequest;
import com.gtech.automaticbroker.enginebroker.service.InstrumentExtractionAiProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class InstrumentExtractionAiProviderConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(InstrumentExtractionAiProviderConfiguration.class, TestProviderConfiguration.class);

    @Test
    void selectsTheConfiguredProvider() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(InstrumentExtractionAiProvider.class).providerName()).isEqualTo("ollama");
        });
    }

    @Test
    void failsClearlyWhenTheProviderHasNoExtractionImplementation() {
        contextRunner.withPropertyValues("app.research.ai.provider=unknown").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasRootCauseMessage(
                    "Configured AI provider 'unknown' has no instrument extraction implementation. Available: [ollama]");
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class TestProviderConfiguration {

        @Bean
        @Qualifier("instrumentExtractionAiProviderImplementation")
        InstrumentExtractionAiProvider ollamaProvider() {
            return new InstrumentExtractionAiProvider() {
                @Override
                public InstrumentExtractionAiResponse extract(ResearchAiRequest request) {
                    return null;
                }

                @Override
                public String providerName() {
                    return "ollama";
                }
            };
        }
    }
}
