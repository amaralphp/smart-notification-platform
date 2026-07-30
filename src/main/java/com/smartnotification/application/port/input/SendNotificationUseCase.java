package com.smartnotification.application.port.input;

import com.smartnotification.domain.entity.Notification;

import java.util.concurrent.CompletableFuture;

public interface SendNotificationUseCase {
    Notification send(Notification notification);

    CompletableFuture<Notification> sendAsync(Notification notification);
}
