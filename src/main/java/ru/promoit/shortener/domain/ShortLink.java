package ru.promoit.shortener.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class ShortLink {

    private final String code;
    private final String originalUrl;
    private final UUID ownerId;
    private final Instant createdAt;
    private final Instant expiresAt;
    private int maxClicks;
    private int clicks;

    public ShortLink(String code, String originalUrl, UUID ownerId, Instant createdAt, Instant expiresAt,
                     int maxClicks) {
        this.code = Objects.requireNonNull(code, "code");
        this.originalUrl = Objects.requireNonNull(originalUrl, "originalUrl");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("expiresAt must be after createdAt");
        }
        if (maxClicks <= 0) {
            throw new IllegalArgumentException("maxClicks must be positive");
        }
        this.maxClicks = maxClicks;
    }

    public String getCode() {
        return code;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public synchronized int getMaxClicks() {
        return maxClicks;
    }

    public synchronized int getClicks() {
        return clicks;
    }

    public synchronized int getRemainingClicks() {
        return Math.max(0, maxClicks - clicks);
    }

    public boolean isOwnedBy(UUID userId) {
        return ownerId.equals(userId);
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public synchronized boolean isLimitReached() {
        return clicks >= maxClicks;
    }

    public synchronized ClickOutcome tryClick(Instant now) {
        if (isExpired(now)) {
            return ClickOutcome.EXPIRED;
        }
        if (clicks >= maxClicks) {
            return ClickOutcome.LIMIT_EXCEEDED;
        }
        clicks++;
        return clicks == maxClicks ? ClickOutcome.ACCEPTED_LAST : ClickOutcome.ACCEPTED;
    }

    public synchronized void changeMaxClicks(int newMaxClicks) {
        if (newMaxClicks <= 0) {
            throw new IllegalArgumentException("maxClicks must be positive");
        }
        if (newMaxClicks < clicks) {
            throw new IllegalArgumentException("maxClicks must not be less than clicks already made");
        }
        this.maxClicks = newMaxClicks;
    }
}
