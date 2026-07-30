package com.smartnotification.domain.entity;

import java.time.Instant;

public sealed interface NotificationStatus {

    String value();

    record Pending() implements NotificationStatus {
        @Override
        public String value() {
            return "PENDING";
        }
    }

    record Sent(String provider, Instant timestamp) implements NotificationStatus {
        @Override
        public String value() {
            return "SENT";
        }
    }

    record Failed(String error) implements NotificationStatus {
        @Override
        public String value() {
            return "FAILED";
        }
    }
}
