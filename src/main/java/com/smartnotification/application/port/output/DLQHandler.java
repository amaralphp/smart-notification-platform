package com.smartnotification.application.port.output;

import com.smartnotification.domain.entity.Notification;

public interface DLQHandler {
    void sendToDeadLetterQueue(Notification notification, String reason);

    void sendToDeadLetterQueue(Notification notification, String reason, Throwable exception);
}
