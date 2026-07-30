package com.smartnotification.domain.entity;

public sealed interface Channel {

    String type();

    record Email(String to, String subject, String body) implements Channel {
        @Override
        public String type() {
            return "EMAIL";
        }
    }

    record SMS(String phoneNumber, String message, String senderId) implements Channel {
        @Override
        public String type() {
            return "SMS";
        }
    }

    record Push(String deviceToken, String title, String body, String appId) implements Channel {
        @Override
        public String type() {
            return "PUSH";
        }
    }
}
