package com.gtech.automaticbroker.enginebroker.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.research")
public record ResearchProperties(@NotNull Duration aiTimeout, @DefaultValue("16384") int numCtx,
                                 @DefaultValue("2048") int numPredict) {

    public ResearchProperties {
        if (aiTimeout == null || aiTimeout.isZero() || aiTimeout.isNegative()) {
            throw new IllegalArgumentException("AI timeout must be greater than zero");
        }
        if (numCtx < 2048) {
            throw new IllegalArgumentException("AI context size must be at least 2048 tokens");
        }
        if (numPredict < 256) {
            throw new IllegalArgumentException("AI output limit must be at least 256 tokens");
        }
    }
}
