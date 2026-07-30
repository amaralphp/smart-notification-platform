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
public class SMSNotificationProvider implements NotificationProvider {

    private static final Logger log = LoggerFactory.getLogger(SMSNotificationProvider.class);

    private final String baseUrl;
    private final long timeoutMs;
    private final boolean enabled;

    public SMSNotificationProvider(
        @Value("${app.providers.sms.base-url}") String baseUrl,
        @Value("${app.providers.sms.timeout-ms}") long timeoutMs,
        @Value("${app.providers.sms.enabled}") boolean enabled
    ) {
        this.baseUrl = baseUrl;
        this.timeoutMs = timeoutMs;
        this.enabled = enabled;
    }

    @Override
    public String getProviderName() {
        return "SMSProvider";
    }

    @Override
    public boolean supports(Channel channel) {
        return channel instanceof Channel.SMS;
    }

    @Override
    public CompletableFuture<ProviderResult> send(Channel channel) {
        if (!(channel instanceof Channel.SMS sms)) {
            return CompletableFuture.completedFuture(
                ProviderResult.failure(getProviderName(), 0, "Unsupported channel type"));
        }

        if (!enabled) {
            return CompletableFuture.completedFuture(
                ProviderResult.failure(getProviderName(), 0, "SMS provider is disabled"));
        }

        return CompletableFuture.supplyAsync(() -> {
            var startTime = System.currentTimeMillis();
            try {
                var processingTime = ThreadLocalRandom.current().nextLong(50, timeoutMs);
                Thread.sleep(processingTime);

                if (ThreadLocalRandom.current().nextDouble() < 0.08) {
                    throw new RuntimeException("Simulated SMS provider failure");
                }

                var latency = System.currentTimeMillis() - startTime;
                log.info("SMS sent successfully to {} via {} ({}ms)",
                    sms.phoneNumber(), baseUrl, latency);

                return ProviderResult.success(getProviderName(), latency);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                var latency = System.currentTimeMillis() - startTime;
                return ProviderResult.failure(getProviderName(), latency, "SMS send interrupted");
            } catch (Exception e) {
                var latency = System.currentTimeMillis() - startTime;
                log.error("Failed to send SMS to {}: {}", sms.phoneNumber(), e.getMessage());
                return ProviderResult.failure(getProviderName(), latency, e.getMessage());
            }
        });
    }
}
