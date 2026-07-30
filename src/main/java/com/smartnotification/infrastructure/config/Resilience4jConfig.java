package com.smartnotification.infrastructure.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.Duration;

@Configuration
public class Resilience4jConfig {

    private static final Logger log = LoggerFactory.getLogger(Resilience4jConfig.class);

    @Bean
    @ConditionalOnMissingBean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        var config = CircuitBreakerConfig.custom()
            .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
            .slidingWindowSize(10)
            .minimumNumberOfCalls(5)
            .failureRateThreshold(50)
            .waitDurationInOpenState(Duration.ofSeconds(30))
            .permittedNumberOfCallsInHalfOpenState(3)
            .automaticTransitionFromOpenToHalfOpenEnabled(true)
            .recordExceptions(
                ConnectException.class,
                SocketTimeoutException.class,
                IOException.class,
                RuntimeException.class
            )
            .build();

        var registry = CircuitBreakerRegistry.of(config);

        registry.getEventPublisher()
            .onEntryAdded(event -> log.info("CircuitBreaker '{}' added", event.getAddedEntry().getName()))
            .onEntryRemoved(event -> log.warn("CircuitBreaker '{}' removed", event.getRemovedEntry().getName()));

        registry.getAllCircuitBreakers().forEach(cb -> {
            cb.getEventPublisher()
                .onStateTransition(event ->
                    log.warn("CircuitBreaker '{}' state changed from {} to {}",
                        event.getCircuitBreakerName(), event.getStateTransition().getFromState(),
                        event.getStateTransition().getToState()))
                .onCallNotPermitted(event ->
                    log.error("CircuitBreaker '{}' call not permitted - circuit is OPEN",
                        event.getCircuitBreakerName()));
        });

        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public RetryRegistry retryRegistry() {
        var config = RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(500))
            .retryExceptions(
                ConnectException.class,
                SocketTimeoutException.class,
                IOException.class,
                RuntimeException.class
            )
            .build();

        var registry = RetryRegistry.of(config);

        registry.getEventPublisher()
            .onEntryAdded(event -> log.info("Retry '{}' added", event.getAddedEntry().getName()));

        registry.getAllRetries().forEach(retry -> {
            retry.getEventPublisher()
                .onRetry(event -> log.warn("Retry '{}' attempt {} - {}",
                    event.getName(), event.getNumberOfRetryAttempts(), event.getLastThrowable().getMessage()));
        });

        return registry;
    }
}
