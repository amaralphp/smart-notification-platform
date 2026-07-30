package com.smartnotification.application.port.output;

import com.smartnotification.domain.entity.Notification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository {
    Notification save(Notification notification);

    Optional<Notification> findById(UUID id);

    List<Notification> findByUserId(String userId);

    List<Notification> findByStatus(String status);

    long countByStatus(String status);
}
