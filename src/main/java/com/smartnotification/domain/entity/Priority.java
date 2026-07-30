package com.smartnotification.domain.entity;

public enum Priority {
    LOW(0),
    MEDIUM(1),
    HIGH(2),
    CRITICAL(3);

    private final int level;

    Priority(int level) {
        this.level = level;
    }

    public int getLevel() {
        return level;
    }

    public boolean isHigherThan(Priority other) {
        return this.level > other.level;
    }

    public boolean isCriticalOrHigh() {
        return this == CRITICAL || this == HIGH;
    }
}
