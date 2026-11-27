package ru.promoit.shortener.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Notification(UUID userId, Instant createdAt, NotificationType type, String message) {

    public Notification {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(message, "message");
    }
}
