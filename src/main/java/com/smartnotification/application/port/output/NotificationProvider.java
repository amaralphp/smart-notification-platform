package com.smartnotification.application.port.output;

import com.smartnotification.domain.entity.Channel;

import java.util.concurrent.CompletableFuture;

public interface NotificationProvider {
    String getProviderName();

    boolean supports(Channel channel);

    CompletableFuture<com.smartnotification.application.usecase.ProviderResult> send(Channel channel);
}
