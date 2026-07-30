package com.smartnotification.infrastructure.adapter.provider;

public record ProviderResult(
    boolean success,
    String providerName,
    long latencyMs,
    String errorMessage
) {
    public static ProviderResult success(String providerName, long latencyMs) {
        return new ProviderResult(true, providerName, latencyMs, null);
    }

    public static ProviderResult failure(String providerName, long latencyMs, String errorMessage) {
        return new ProviderResult(false, providerName, latencyMs, errorMessage);
    }
}
