package com.smartnotification.application.usecase;

import com.smartnotification.application.port.input.SendNotificationUseCase;
import com.smartnotification.application.port.output.DLQHandler;
import com.smartnotification.application.port.output.NotificationProvider;
import com.smartnotification.application.port.output.NotificationRepository;
import com.smartnotification.application.port.output.UserPreferenceRepository;
import com.smartnotification.domain.entity.Channel;
import com.smartnotification.domain.entity.Notification;
import com.smartnotification.domain.service.ChannelSelector;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.StructuredTaskScope;
import java.util.function.Supplier;

@Service
public class SendNotificationService implements SendNotificationUseCase {

    private static final Logger log = LoggerFactory.getLogger(SendNotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserPreferenceRepository userPreferenceRepository;
    private final ChannelSelector channelSelector;
    private final List<NotificationProvider> providers;
    private final DLQHandler dlqHandler;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;

    public SendNotificationService(
        NotificationRepository notificationRepository,
        UserPreferenceRepository userPreferenceRepository,
        ChannelSelector channelSelector,
        List<NotificationProvider> providers,
        DLQHandler dlqHandler,
        CircuitBreakerRegistry circuitBreakerRegistry,
        RetryRegistry retryRegistry
    ) {
        this.notificationRepository = notificationRepository;
        this.userPreferenceRepository = userPreferenceRepository;
        this.channelSelector = channelSelector;
        this.providers = providers;
        this.dlqHandler = dlqHandler;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.retryRegistry = retryRegistry;
    }

    @Override
    @Transactional
    public Notification send(Notification notification) {
        var saved = notificationRepository.save(notification);
        var result = dispatchToProvider(saved);
        var updated = notificationRepository.save(result.notification());

        if (!result.success()) {
            dlqHandler.sendToDeadLetterQueue(updated, result.errorMessage());
        }

        return updated;
    }

    @Override
    public CompletableFuture<Notification> sendAsync(Notification notification) {
        return CompletableFuture.supplyAsync(() -> send(notification));
    }

    public DispatchResult dispatchToProvider(Notification notification) {
        var channel = resolveChannel(notification);
        if (channel.isEmpty()) {
            log.warn("No suitable channel found for user {} notification {}", notification.userId(), notification.id());
            return new DispatchResult(
                notification.markFailed("No suitable channel available"),
                false,
                "No suitable channel available"
            );
        }

        var finalChannel = channel.get();
        var updatedNotification = new Notification(
            notification.id(), notification.userId(), notification.title(),
            notification.body(), finalChannel, notification.priority(),
            notification.status(), notification.createdAt(), null,
            notification.retryCount(), notification.maxRetries()
        );

        var matchingProviders = providers.stream()
            .filter(p -> p.supports(finalChannel))
            .toList();

        if (matchingProviders.isEmpty()) {
            log.warn("No provider found for channel {} notification {}", finalChannel.type(), notification.id());
            return new DispatchResult(
                updatedNotification.markFailed("No provider for channel: " + finalChannel.type()),
                false,
                "No provider for channel: " + finalChannel.type()
            );
        }

        try (var scope = new StructuredTaskScope.ShutdownOnSuccess<ProviderResult>()) {
            matchingProviders.forEach(p ->
                scope.fork(() -> sendWithResilience(p, finalChannel)));

            scope.join();

            var result = scope.result();
            var sent = updatedNotification.markSent(result.providerName());
            channelSelector.recordSuccess(updatedNotification.userId(), finalChannel.type());
            log.info("Notification {} sent via {} in {}ms", notification.id(), result.providerName(), result.latencyMs());
            return new DispatchResult(sent, true, null);

        } catch (IllegalStateException e) {
            var errorMsg = "All providers failed for notification " + notification.id();
            log.warn(errorMsg);
            channelSelector.recordFailure(updatedNotification.userId(), finalChannel.type());
            return new DispatchResult(updatedNotification.markFailed(errorMsg), false, errorMsg);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            var errorMsg = "Notification dispatch interrupted: " + e.getMessage();
            log.error(errorMsg);
            return new DispatchResult(updatedNotification.markFailed(errorMsg), false, errorMsg);
        } catch (Exception e) {
            var errorMsg = "Unexpected error dispatching notification: " + e.getMessage();
            log.error(errorMsg, e);
            return new DispatchResult(updatedNotification.markFailed(errorMsg), false, errorMsg);
        }
    }

    private Optional<Channel> resolveChannel(Notification notification) {
        var preferences = userPreferenceRepository.findByUserId(notification.userId());

        if (preferences.isPresent()) {
            var pref = preferences.get();
            var selectedChannelType = channelSelector.selectBestChannel(pref, notification.priority());
            if (selectedChannelType.isPresent()) {
                return Optional.of(channelSelector.buildChannel(
                    selectedChannelType.get(), notification.userId(),
                    notification.title(), notification.body()
                ));
            }
            if (notification.priority().isCriticalOrHigh()) {
                return Optional.of(notification.channel());
            }
            return Optional.empty();
        }

        return Optional.of(notification.channel());
    }

    private ProviderResult sendWithResilience(NotificationProvider provider, Channel channel) {
        var cbName = provider.getProviderName().toLowerCase().replaceAll("\\s+", "-") + "-provider";
        var retryName = provider.getProviderName().toLowerCase().replaceAll("\\s+", "-") + "-retry";

        var circuitBreaker = circuitBreakerRegistry.circuitBreaker(cbName);
        var retry = retryRegistry.retry(retryName);

        Supplier<ProviderResult> decorated = Retry.decorateSupplier(retry,
            CircuitBreaker.decorateSupplier(circuitBreaker, () -> sendWithMetrics(provider, channel)));

        var result = decorated.get();
        if (!result.success()) {
            throw new ProviderFailedException(result.errorMessage());
        }
        return result;
    }

    private ProviderResult sendWithMetrics(NotificationProvider provider, Channel channel) {
        var start = Instant.now();
        try {
            var future = provider.send(channel);
            var result = future.join();
            var latency = Duration.between(start, Instant.now()).toMillis();
            log.debug("Provider {} returned {} in {}ms", provider.getProviderName(), result.success(), latency);
            return new ProviderResult(result.success(), result.providerName(), latency, result.errorMessage());
        } catch (Exception e) {
            var latency = Duration.between(start, Instant.now()).toMillis();
            log.error("Provider {} failed after {}ms: {}", provider.getProviderName(), latency, e.getMessage());
            return ProviderResult.failure(provider.getProviderName(), latency, e.getMessage());
        }
    }

    private static class ProviderFailedException extends RuntimeException {
        ProviderFailedException(String message) {
            super(message);
        }
    }

    public record DispatchResult(Notification notification, boolean success, String errorMessage) {}
}
