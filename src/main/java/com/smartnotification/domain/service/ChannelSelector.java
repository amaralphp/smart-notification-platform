package com.smartnotification.domain.service;

import com.smartnotification.domain.entity.Channel;
import com.smartnotification.domain.entity.Priority;
import com.smartnotification.domain.entity.UserPreference;

import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class ChannelSelector {

    private static final Map<String, Map<String, ChannelMetrics>> successRateCache = new ConcurrentHashMap<>();

    private record ChannelMetrics(long sent, long failed) {
        double successRate() {
            long total = sent + failed;
            return total == 0 ? 1.0 : (double) sent / total;
        }
    }

    public Optional<String> selectBestChannel(
        UserPreference preference,
        Priority priority
    ) {
        var now = LocalTime.now();
        boolean isQuietHours = preference.isInQuietHours(now);

        if (isQuietHours && !priority.isCriticalOrHigh()) {
            return Optional.empty();
        }

        var userId = preference.userId();
        var channels = preference.preferredChannels();
        var userMetrics = successRateCache.getOrDefault(userId, Map.of());

        return channels.stream()
            .map(ch -> Map.entry(ch, userMetrics.getOrDefault(ch, new ChannelMetrics(1, 0))))
            .filter(e -> !isQuietHours || "EMAIL".equals(e.getKey()))
            .max(Comparator.comparingDouble(e -> scoreChannel(e.getKey(), e.getValue(), priority, channels.size())))
            .map(Map.Entry::getKey);
    }

    private double scoreChannel(
        String channel,
        ChannelMetrics metrics,
        Priority priority,
        int totalChannels
    ) {
        double baseScore = switch (channel) {
            case "CRITICAL" -> priority == Priority.CRITICAL ? 100 : 10;
            case "EMAIL" -> 50;
            case "SMS" -> 70;
            case "PUSH" -> 80;
            default -> 30;
        };
        double successScore = metrics.successRate() * 100;
        double channelRankFactor = 1.0 - ((double) channel.hashCode() % 3) / 10;
        return baseScore * 0.4 + successScore * 0.4 + channelRankFactor * 0.2;
    }

    public void recordSuccess(String userId, String channel) {
        successRateCache
            .computeIfAbsent(userId, k -> new ConcurrentHashMap<>())
            .merge(channel, new ChannelMetrics(1, 0), (a, b) ->
                new ChannelMetrics(a.sent + 1, a.failed));
    }

    public void recordFailure(String userId, String channel) {
        successRateCache
            .computeIfAbsent(userId, k -> new ConcurrentHashMap<>())
            .merge(channel, new ChannelMetrics(0, 1), (a, b) ->
                new ChannelMetrics(a.sent, a.failed + 1));
    }

    public Channel buildChannel(String type, String recipientId, String title, String body) {
        return switch (type.toUpperCase()) {
            case "EMAIL" -> new Channel.Email(recipientId, title, body);
            case "SMS" -> new Channel.SMS(recipientId, body.length() > 160 ? body.substring(0, 157) + "..." : body, "SNP");
            case "PUSH" -> new Channel.Push(recipientId, title, body, "smart-notification");
            default -> throw new IllegalArgumentException("Unsupported channel: " + type);
        };
    }
}
