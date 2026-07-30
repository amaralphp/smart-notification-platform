package com.smartnotification.infrastructure.adapter.provider;

import com.smartnotification.application.port.output.NotificationProvider;
import com.smartnotification.application.usecase.ProviderResult;
import com.smartnotification.domain.entity.Channel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class EmailNotificationProvider implements NotificationProvider {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationProvider.class);

    private final String baseUrl;
    private final long timeoutMs;
    private final boolean enabled;

    public EmailNotificationProvider(
        @Value("${app.providers.email.base-url}") String baseUrl,
        @Value("${app.providers.email.timeout-ms}") long timeoutMs,
        @Value("${app.providers.email.enabled}") boolean enabled
    ) {
        this.baseUrl = baseUrl;
        this.timeoutMs = timeoutMs;
        this.enabled = enabled;
    }

    @Override
    public String getProviderName() {
        return "EmailProvider";
    }

    @Override
    public boolean supports(Channel channel) {
        return channel instanceof Channel.Email;
    }

    @Override
    public CompletableFuture<ProviderResult> send(Channel channel) {
        if (!(channel instanceof Channel.Email email)) {
            return CompletableFuture.completedFuture(
                ProviderResult.failure(getProviderName(), 0, "Unsupported channel type"));
        }

        if (!enabled) {
            return CompletableFuture.completedFuture(
                ProviderResult.failure(getProviderName(), 0, "Email provider is disabled"));
        }

        return CompletableFuture.supplyAsync(() -> {
            var startTime = System.currentTimeMillis();
            try {
                var processingTime = ThreadLocalRandom.current().nextLong(100, timeoutMs);
                Thread.sleep(processingTime);

                if (ThreadLocalRandom.current().nextDouble() < 0.05) {
                    throw new RuntimeException("Simulated email provider failure");
                }

                var latency = System.currentTimeMillis() - startTime;
                log.info("Email sent successfully to {} via {} ({}ms)",
                    email.to(), baseUrl, latency);

                return ProviderResult.success(getProviderName(), latency);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                var latency = System.currentTimeMillis() - startTime;
                return ProviderResult.failure(getProviderName(), latency, "Email send interrupted");
            } catch (Exception e) {
                var latency = System.currentTimeMillis() - startTime;
                log.error("Failed to send email to {}: {}", email.to(), e.getMessage());
                return ProviderResult.failure(getProviderName(), latency, e.getMessage());
            }
        });
    }
}
