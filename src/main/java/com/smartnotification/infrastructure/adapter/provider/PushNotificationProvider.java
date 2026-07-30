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
public class PushNotificationProvider implements NotificationProvider {

    private static final Logger log = LoggerFactory.getLogger(PushNotificationProvider.class);

    private final String baseUrl;
    private final long timeoutMs;
    private final boolean enabled;

    public PushNotificationProvider(
        @Value("${app.providers.push.base-url}") String baseUrl,
        @Value("${app.providers.push.timeout-ms}") long timeoutMs,
        @Value("${app.providers.push.enabled}") boolean enabled
    ) {
        this.baseUrl = baseUrl;
        this.timeoutMs = timeoutMs;
        this.enabled = enabled;
    }

    @Override
    public String getProviderName() {
        return "PushProvider";
    }

    @Override
    public boolean supports(Channel channel) {
        return channel instanceof Channel.Push;
    }

    @Override
    public CompletableFuture<ProviderResult> send(Channel channel) {
        if (!(channel instanceof Channel.Push push)) {
            return CompletableFuture.completedFuture(
                ProviderResult.failure(getProviderName(), 0, "Unsupported channel type"));
        }

        if (!enabled) {
            return CompletableFuture.completedFuture(
                ProviderResult.failure(getProviderName(), 0, "Push provider is disabled"));
        }

        return CompletableFuture.supplyAsync(() -> {
            var startTime = System.currentTimeMillis();
            try {
                var processingTime = ThreadLocalRandom.current().nextLong(30, timeoutMs);
                Thread.sleep(processingTime);

                if (ThreadLocalRandom.current().nextDouble() < 0.03) {
                    throw new RuntimeException("Simulated push provider failure");
                }

                var latency = System.currentTimeMillis() - startTime;
                log.info("Push notification sent to device {} via {} ({}ms)",
                    push.deviceToken(), baseUrl, latency);

                return ProviderResult.success(getProviderName(), latency);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                var latency = System.currentTimeMillis() - startTime;
                return ProviderResult.failure(getProviderName(), latency, "Push send interrupted");
            } catch (Exception e) {
                var latency = System.currentTimeMillis() - startTime;
                log.error("Failed to send push to device {}: {}", push.deviceToken(), e.getMessage());
                return ProviderResult.failure(getProviderName(), latency, e.getMessage());
            }
        });
    }
}
