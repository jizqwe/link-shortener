package ru.promoit.shortener.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShortLinkTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private ShortLink link(int maxClicks) {
        return new ShortLink("abc123", "https://example.com", UUID.randomUUID(), NOW, NOW.plus(Duration.ofHours(1)),
                maxClicks);
    }

    @Test
    void countsClicksUntilLimit() {
        ShortLink link = link(2);
        assertEquals(ClickOutcome.ACCEPTED, link.tryClick(NOW));
        assertEquals(ClickOutcome.ACCEPTED_LAST, link.tryClick(NOW));
        assertEquals(ClickOutcome.LIMIT_EXCEEDED, link.tryClick(NOW));
        assertEquals(2, link.getClicks());
        assertTrue(link.isLimitReached());
    }

    @Test
    void reportsExpirationAtExactBoundary() {
        ShortLink link = link(5);
        assertFalse(link.isExpired(NOW.plus(Duration.ofMinutes(59))));
        assertTrue(link.isExpired(NOW.plus(Duration.ofHours(1))));
        assertEquals(ClickOutcome.EXPIRED, link.tryClick(NOW.plus(Duration.ofHours(2))));
        assertEquals(0, link.getClicks());
    }

    @Test
    void rejectsLimitBelowClicks() {
        ShortLink link = link(3);
        link.tryClick(NOW);
        link.tryClick(NOW);
        assertThrows(IllegalArgumentException.class, () -> link.changeMaxClicks(1));
        link.changeMaxClicks(5);
        assertEquals(3, link.getRemainingClicks());
    }

    @Test
    void rejectsNonPositiveLimit() {
        assertThrows(IllegalArgumentException.class, () -> link(0));
    }
}
