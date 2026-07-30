package com.smartnotification.infrastructure.adapter.persistence;

import com.smartnotification.application.port.output.NotificationRepository;
import com.smartnotification.domain.entity.Channel;
import com.smartnotification.domain.entity.Notification;
import com.smartnotification.domain.entity.NotificationStatus;
import com.smartnotification.domain.entity.Priority;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class NotificationRepositoryAdapter implements NotificationRepository {

    private final NotificationJpaRepository jpaRepository;

    public NotificationRepositoryAdapter(NotificationJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Notification save(Notification notification) {
        var entity = toEntity(notification);
        var saved = jpaRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Notification> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<Notification> findByUserId(String userId) {
        return jpaRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .map(this::toDomain)
            .toList();
    }

    @Override
    public List<Notification> findByStatus(String status) {
        return jpaRepository.findByStatusOrderByCreatedAtDesc(status)
            .stream()
            .map(this::toDomain)
            .toList();
    }

    @Override
    public long countByStatus(String status) {
        return jpaRepository.countByStatus(status);
    }

    private NotificationEntity toEntity(Notification domain) {
        var channelType = domain.channel().type();
        String providerName = null;
        String errorMessage = null;

        if (domain.status() instanceof NotificationStatus.Sent sent) {
            providerName = sent.provider();
        } else if (domain.status() instanceof NotificationStatus.Failed failed) {
            errorMessage = failed.error();
        }

        return new NotificationEntity(
            domain.id(), domain.userId(), domain.title(), domain.body(),
            channelType, domain.priority().name(), domain.status().value(),
            providerName, null, errorMessage,
            domain.retryCount(), domain.maxRetries(),
            domain.createdAt(), domain.sentAt()
        );
    }

    private Notification toDomain(NotificationEntity entity) {
        var channel = buildChannel(entity.getChannel(), entity.getUserId(),
            entity.getTitle(), entity.getBody());
        var priority = Priority.valueOf(entity.getPriority());
        var status = buildStatus(entity.getStatus(), entity.getProviderName(),
            entity.getSentAt(), entity.getErrorMessage());

        return new Notification(
            entity.getId(), entity.getUserId(), entity.getTitle(), entity.getBody(),
            channel, priority, status, entity.getCreatedAt(), entity.getSentAt(),
            entity.getRetryCount(), entity.getMaxRetries()
        );
    }

    private Channel buildChannel(String type, String userId, String title, String body) {
        return switch (type.toUpperCase()) {
            case "EMAIL" -> new Channel.Email(userId, title, body);
            case "SMS" -> new Channel.SMS(userId, body, "SNP");
            case "PUSH" -> new Channel.Push(userId, title, body, "smart-notification");
            default -> new Channel.Email(userId, title, body);
        };
    }

    private NotificationStatus buildStatus(String status, String providerName,
                                           java.time.Instant sentAt, String errorMessage) {
        return switch (status.toUpperCase()) {
            case "PENDING" -> new NotificationStatus.Pending();
            case "SENT" -> new NotificationStatus.Sent(
                providerName != null ? providerName : "unknown",
                sentAt != null ? sentAt : java.time.Instant.now()
            );
            case "FAILED" -> new NotificationStatus.Failed(
                errorMessage != null ? errorMessage : "Unknown error"
            );
            default -> new NotificationStatus.Pending();
        };
    }
}
