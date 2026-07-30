package com.smartnotification.infrastructure.adapter.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SendNotificationRequest(
    @NotBlank(message = "userId is required")
    @Size(max = 100, message = "userId must not exceed 100 characters")
    String userId,

    @NotBlank(message = "title is required")
    @Size(max = 500, message = "title must not exceed 500 characters")
    String title,

    @NotBlank(message = "body is required")
    @Size(max = 10000, message = "body must not exceed 10000 characters")
    String body,

    @Pattern(regexp = "^(EMAIL|SMS|PUSH)$", message = "channel must be one of: EMAIL, SMS, PUSH")
    String channel,

    @Pattern(regexp = "^(LOW|MEDIUM|HIGH|CRITICAL)$", message = "priority must be one of: LOW, MEDIUM, HIGH, CRITICAL")
    String priority,

    @jakarta.validation.constraints.Min(value = 1, message = "maxRetries must be at least 1")
    @jakarta.validation.constraints.Max(value = 10, message = "maxRetries must not exceed 10")
    Integer maxRetries
) {
    public SendNotificationRequest {
        if (channel == null || channel.isBlank()) {
            channel = "EMAIL";
        }
        if (priority == null || priority.isBlank()) {
            priority = "MEDIUM";
        }
        if (maxRetries == null || maxRetries < 1) {
            maxRetries = 3;
        }
    }
}
