package com.smartnotification.infrastructure.adapter.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.smartnotification.application.port.output.DLQHandler;
import com.smartnotification.domain.entity.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
public class NotificationKafkaProducer implements DLQHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationKafkaProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String notificationTopic;
    private final String dlqTopic;
    private final ObjectMapper mapper;

    public NotificationKafkaProducer(
        KafkaTemplate<String, Object> kafkaTemplate,
        @Value("${spring.kafka.topic.notification-events}") String notificationTopic,
        @Value("${spring.kafka.topic.notification-dlq}") String dlqTopic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.notificationTopic = notificationTopic;
        this.dlqTopic = dlqTopic;
        this.mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .findAndRegisterModules();
    }

    public CompletableFuture<SendResult<String, Object>> sendNotification(Notification notification) {
        try {
            var payload = mapper.writeValueAsString(new NotificationMessage(notification));
            var future = kafkaTemplate.send(notificationTopic, notification.userId(), payload);
            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to send notification {} to Kafka: {}", notification.id(), ex.getMessage());
                } else {
                    log.debug("Notification {} sent to Kafka topic {} at offset {}",
                        notification.id(), notificationTopic, result.getRecordMetadata().offset());
                }
            });
            return future;
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize notification {}: {}", notification.id(), e.getMessage());
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public void sendToDeadLetterQueue(Notification notification, String reason) {
        try {
            var payload = mapper.writeValueAsString(new DLQMessage(notification, reason, null));
            kafkaTemplate.send(dlqTopic, notification.userId(), payload)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to send notification {} to DLQ: {}", notification.id(), ex.getMessage());
                    } else {
                        log.warn("Notification {} sent to DLQ. Reason: {}", notification.id(), reason);
                    }
                });
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize DLQ message for notification {}: {}", notification.id(), e.getMessage());
        }
    }

    @Override
    public void sendToDeadLetterQueue(Notification notification, String reason, Throwable exception) {
        try {
            var payload = mapper.writeValueAsString(new DLQMessage(notification, reason, exception.getMessage()));
            kafkaTemplate.send(dlqTopic, notification.userId(), payload)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to send DLQ message: {}", ex.getMessage());
                    }
                });
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize DLQ message: {}", e.getMessage());
        }
    }

    private record NotificationMessage(
        String id, String userId, String title, String body,
        String channel, String priority, String status,
        String createdAt, int retryCount, int maxRetries
    ) {
        NotificationMessage(Notification n) {
            this(
                n.id().toString(), n.userId(), n.title(), n.body(),
                n.channel().type(), n.priority().name(), n.status().value(),
                n.createdAt().toString(), n.retryCount(), n.maxRetries()
            );
        }
    }

    private record DLQMessage(
        String notificationId, String userId, String reason,
        String exceptionMessage, String timestamp
    ) {
        DLQMessage(Notification n, String reason, String exceptionMessage) {
            this(
                n.id().toString(), n.userId(), reason, exceptionMessage,
                java.time.Instant.now().toString()
            );
        }
    }
}
