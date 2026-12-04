package com.example.ragsearch.config;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Отказоустойчивость вызовов LLM: ретраи с паузой, программно, без AOP. */
@Configuration
public class ResilienceConfig {

    @Bean
    public Retry llmRetry() {
        return Retry.of("llm", RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(300))
            .build());
    }
}
