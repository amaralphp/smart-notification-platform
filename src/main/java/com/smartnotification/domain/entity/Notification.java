package com.smartnotification.domain.entity;

import java.time.Instant;
import java.util.UUID;

public record Notification(
    UUID id,
    String userId,
    String title,
    String body,
    Channel channel,
    Priority priority,
    NotificationStatus status,
    Instant createdAt,
    Instant sentAt,
    int retryCount,
    int maxRetries
) {
    public Notification {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("body must not be blank");
        }
        if (channel == null) {
            throw new IllegalArgumentException("channel must not be null");
        }
        if (priority == null) {
            priority = Priority.MEDIUM;
        }
        if (status == null) {
            status = new NotificationStatus.Pending();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (maxRetries <= 0) {
            maxRetries = 3;
        }
    }

    public Notification markSent(String provider) {
        return new Notification(
            id, userId, title, body, channel, priority,
            new NotificationStatus.Sent(provider, Instant.now()),
            createdAt, Instant.now(), retryCount, maxRetries
        );
    }

    public Notification markFailed(String error) {
        return new Notification(
            id, userId, title, body, channel, priority,
            new NotificationStatus.Failed(error),
            createdAt, null, retryCount + 1, maxRetries
        );
    }

    public boolean canRetry() {
        return retryCount < maxRetries;
    }

    public boolean isSent() {
        return status instanceof NotificationStatus.Sent;
    }

    public boolean isFailed() {
        return status instanceof NotificationStatus.Failed;
    }

    public boolean isPending() {
        return status instanceof NotificationStatus.Pending;
    }
}
