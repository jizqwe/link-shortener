package ru.promoit.shortener.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.promoit.shortener.domain.Notification;
import ru.promoit.shortener.domain.NotificationType;
import ru.promoit.shortener.domain.ShortLink;
import ru.promoit.shortener.support.TestContext;

class ExpirationSchedulerTest {

    @Test
    void automaticallyRemovesExpiredLinksInBackground() throws InterruptedException {
        TestContext ctx = new TestContext(Duration.ofHours(1));
        ShortLink link = ctx.service.create(null, "https://example.com", null);
        List<Notification> notifications = new ArrayList<>();
        try (ExpirationScheduler scheduler = new ExpirationScheduler(ctx.service, Duration.ofMillis(20))) {
            scheduler.start();
            Thread.sleep(100);
            assertTrue(ctx.repository.findByCode(link.getCode()).isPresent());
            ctx.clock.advance(Duration.ofHours(1));
            long deadline = System.currentTimeMillis() + 5_000;
            while (notifications.isEmpty() && System.currentTimeMillis() < deadline) {
                notifications.addAll(ctx.notifications.pull(link.getOwnerId()));
                Thread.sleep(10);
            }
        }
        assertTrue(ctx.repository.findByCode(link.getCode()).isEmpty());
        notifications.addAll(ctx.notifications.pull(link.getOwnerId()));
        assertEquals(1, notifications.size());
        assertEquals(NotificationType.EXPIRED, notifications.get(0).type());
    }

    @Test
    void cleanupRemovesExpiredLinksSynchronously() {
        TestContext ctx = new TestContext(Duration.ofDays(1));
        ShortLink link = ctx.service.create(null, "https://example.com", null);
        ExpirationScheduler scheduler = new ExpirationScheduler(ctx.service, Duration.ofMinutes(1));
        ctx.clock.advance(Duration.ofDays(1).plusSeconds(1));
        scheduler.cleanup();
        scheduler.close();
        assertTrue(ctx.repository.findByCode(link.getCode()).isEmpty());
    }

    @Test
    void rejectsNonPositiveInterval() {
        TestContext ctx = new TestContext();
        assertThrows(IllegalArgumentException.class, () -> new ExpirationScheduler(ctx.service, Duration.ZERO));
    }
}
