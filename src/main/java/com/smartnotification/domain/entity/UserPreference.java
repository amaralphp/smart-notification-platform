package com.smartnotification.domain.entity;

import java.time.LocalTime;
import java.util.List;

public record UserPreference(
    String userId,
    List<String> preferredChannels,
    LocalTime quietHoursStart,
    LocalTime quietHoursEnd,
    int maxRetries
) {
    public UserPreference {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        if (preferredChannels == null || preferredChannels.isEmpty()) {
            preferredChannels = List.of("EMAIL");
        }
        if (maxRetries <= 0) {
            maxRetries = 3;
        }
    }

    public boolean isInQuietHours(LocalTime now) {
        if (quietHoursStart == null || quietHoursEnd == null) {
            return false;
        }
        if (quietHoursStart.isBefore(quietHoursEnd)) {
            return !now.isBefore(quietHoursStart) && !now.isAfter(quietHoursEnd);
        }
        return !now.isBefore(quietHoursStart) || !now.isAfter(quietHoursEnd);
    }

    public boolean supportsChannel(String channelType) {
        return preferredChannels.stream()
            .anyMatch(c -> c.equalsIgnoreCase(channelType));
    }
}
