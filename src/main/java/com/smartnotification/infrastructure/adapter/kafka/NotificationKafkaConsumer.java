package com.smartnotification.infrastructure.adapter.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.smartnotification.application.port.input.SendNotificationUseCase;
import com.smartnotification.domain.entity.Channel;
import com.smartnotification.domain.entity.Notification;
import com.smartnotification.domain.entity.NotificationStatus;
import com.smartnotification.domain.entity.Priority;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Component
public class NotificationKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationKafkaConsumer.class);

    private final SendNotificationUseCase sendNotificationUseCase;
    private final ObjectMapper mapper;
    private final NotificationKafkaProducer dlqProducer;

    public NotificationKafkaConsumer(
        SendNotificationUseCase sendNotificationUseCase,
        NotificationKafkaProducer dlqProducer
    ) {
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.dlqProducer = dlqProducer;
        this.mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .findAndRegisterModules();
    }

    @KafkaListener(
        topics = "${spring.kafka.topic.notification-events}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void consume(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        var startTime = Instant.now();
        try {
            var payload = record.value();
            var notification = parseNotification(payload);

            if (notification == null) {
                log.warn("Failed to parse notification from Kafka at offset {}", record.offset());
                ack.acknowledge();
                return;
            }

            log.info("Consumed notification {} for user {} channel {} from topic {}",
                notification.id(), notification.userId(), notification.channel().type(), record.topic());

            var result = sendNotificationUseCase.send(notification);

            if (result.isSent()) {
                log.info("Successfully processed notification {} via {}", result.id(), result.channel().type());
            } else if (result.isFailed()) {
                log.error("Failed to process notification {}: {}", result.id(),
                    result.status() instanceof NotificationStatus.Failed f ? f.error() : "unknown");
                dlqProducer.sendToDeadLetterQueue(result, "Processing failed after all retries");
            }

            ack.acknowledge();
            log.debug("Notification {} processed in {}ms",
                notification.id(), Duration.between(startTime, Instant.now()).toMillis());

        } catch (Exception e) {
            log.error("Error processing notification from Kafka offset {}: {}",
                record.offset(), e.getMessage(), e);
            dlqProducer.sendToDeadLetterQueue(
                null, "Deserialization error: " + e.getMessage(), e
            );
            ack.acknowledge();
        }
    }

    private Notification parseNotification(Object payload) {
        try {
            JsonNode node;
            if (payload instanceof JsonNode jsonNode) {
                node = jsonNode;
            } else if (payload instanceof String str) {
                node = mapper.readTree(str);
            } else {
                node = mapper.valueToTree(payload);
            }

            var id = node.has("id") && !node.get("id").isNull()
                ? UUID.fromString(node.get("id").asText())
                : UUID.randomUUID();

            var userId = node.get("userId").asText();
            var title = node.get("title").asText();
            var body = node.get("body").asText();
            var channelType = node.has("channel") ? node.get("channel").asText("EMAIL") : "EMAIL";
            var priorityStr = node.has("priority") ? node.get("priority").asText("MEDIUM") : "MEDIUM";

            var channel = switch (channelType.toUpperCase()) {
                case "SMS" -> new Channel.SMS(userId, body, "SNP");
                case "PUSH" -> new Channel.Push(userId, title, body, "smart-notification");
                default -> new Channel.Email(userId, title, body);
            };

            var priority = Priority.valueOf(priorityStr.toUpperCase());
            var maxRetries = node.has("maxRetries") ? node.get("maxRetries").asInt(3) : 3;
            var createdAt = node.has("createdAt") && !node.get("createdAt").isNull()
                ? Instant.parse(node.get("createdAt").asText())
                : Instant.now();

            return new Notification(
                id, userId, title, body, channel, priority,
                null, createdAt, null, 0, maxRetries
            );
        } catch (Exception e) {
            log.error("Error parsing notification payload: {}", e.getMessage());
            return null;
        }
    }
}
