package com.smartnotification.infrastructure.adapter.rest;

import com.smartnotification.application.port.input.SendNotificationUseCase;
import com.smartnotification.domain.entity.Channel;
import com.smartnotification.domain.entity.Notification;
import com.smartnotification.domain.entity.Priority;
import com.smartnotification.infrastructure.adapter.rest.dto.SendNotificationRequest;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    private final SendNotificationUseCase sendNotificationUseCase;

    public NotificationController(SendNotificationUseCase sendNotificationUseCase) {
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @PostMapping(value = "/send", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> sendNotification(
        @Valid @RequestBody SendNotificationRequest request
    ) {
        log.info("Received send notification request for user: {}", request.userId());

        var notification = buildNotification(request);
        var result = sendNotificationUseCase.send(notification);

        var response = Map.<String, Object>of(
            "id", result.id().toString(),
            "status", result.status().value(),
            "channel", result.channel().type(),
            "userId", result.userId(),
            "sent", result.isSent(),
            "createdAt", result.createdAt().toString()
        );

        var status = result.isSent() ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(response);
    }

    @PostMapping(value = "/sendAsync", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> sendNotificationAsync(
        @Valid @RequestBody SendNotificationRequest request
    ) {
        log.info("Received async send notification request for user: {}", request.userId());

        var notification = buildNotification(request);
        var future = sendNotificationUseCase.sendAsync(notification);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Async notification {} failed: {}", notification.id(), ex.getMessage());
            } else {
                log.info("Async notification {} completed with status {}", result.id(), result.status().value());
            }
        });

        var response = Map.<String, Object>of(
            "id", notification.id().toString(),
            "status", "QUEUED",
            "message", "Notification queued for async processing",
            "userId", request.userId()
        );

        return ResponseEntity.accepted().body(response);
    }

    private Notification buildNotification(SendNotificationRequest request) {
        var channel = switch (request.channel().toUpperCase()) {
            case "SMS" -> new Channel.SMS(request.userId(), request.body(), "SNP");
            case "PUSH" -> new Channel.Push(request.userId(), request.title(), request.body(), "smart-notification");
            default -> new Channel.Email(request.userId(), request.title(), request.body());
        };

        var priority = Priority.valueOf(request.priority().toUpperCase());

        return new Notification(
            UUID.randomUUID(),
            request.userId(),
            request.title(),
            request.body(),
            channel,
            priority,
            null,
            Instant.now(),
            null,
            0,
            request.maxRetries()
        );
    }
}
