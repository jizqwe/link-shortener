package ru.promoit.shortener.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import ru.promoit.shortener.core.exception.AccessDeniedException;
import ru.promoit.shortener.core.exception.InvalidUrlException;
import ru.promoit.shortener.core.exception.LinkExpiredException;
import ru.promoit.shortener.core.exception.LinkLimitExceededException;
import ru.promoit.shortener.core.exception.LinkNotFoundException;
import ru.promoit.shortener.core.exception.ValidationException;
import ru.promoit.shortener.domain.Notification;
import ru.promoit.shortener.domain.NotificationType;
import ru.promoit.shortener.domain.ShortLink;
import ru.promoit.shortener.support.TestContext;

class LinkServiceTest {

    private static final String URL = "https://www.baeldung.com/java-9-http-client";

    private final TestContext ctx = new TestContext();
    private final LinkService service = ctx.service;

    @Test
    void generatesUserUuidOnFirstCreate() {
        ShortLink link = service.create(null, URL, null);
        assertNotNull(link.getOwnerId());
        assertTrue(service.isKnownUser(link.getOwnerId()));
        assertEquals(10, link.getMaxClicks());
        assertEquals(ctx.clock.instant().plus(TestContext.TTL), link.getExpiresAt());
        assertTrue(service.shortUrl(link).startsWith("clck.ru/"));
    }

    @Test
    void sameUrlFromDifferentUsersGivesDifferentShortLinks() {
        ShortLink first = service.create(null, URL, null);
        ShortLink second = service.create(null, URL, null);
        assertNotEquals(first.getOwnerId(), second.getOwnerId());
        assertNotEquals(first.getCode(), second.getCode());
        assertEquals(URL, service.resolve(service.shortUrl(first)));
        assertEquals(URL, service.resolve(service.shortUrl(second)));
    }

    @Test
    void userCanOwnManyIsolatedLinks() {
        UUID alice = service.create(null, URL, null).getOwnerId();
        service.create(alice, "https://ru.stackoverflow.com", 3);
        service.create(alice, URL, 5);
        UUID bob = service.create(null, "https://example.com", null).getOwnerId();
        assertEquals(3, service.listLinks(alice).size());
        assertEquals(1, service.listLinks(bob).size());
        assertTrue(service.listLinks(bob).stream().allMatch(link -> link.isOwnedBy(bob)));
    }

    @Test
    void retriesOnCodeCollision() {
        Deque<String> codes = new ArrayDeque<>(List.of("AAAAAA", "AAAAAA", "BBBBBB"));
        TestContext collisions = new TestContext(TestContext.TTL, length -> codes.poll());
        ShortLink first = collisions.service.create(null, URL, null);
        ShortLink second = collisions.service.create(null, URL, null);
        assertEquals("AAAAAA", first.getCode());
        assertEquals("BBBBBB", second.getCode());
    }

    @Test
    void increasesCodeLengthWhenSpaceIsExhausted() {
        TestContext collisions = new TestContext(TestContext.TTL, length -> "X".repeat(length));
        ShortLink first = collisions.service.create(null, URL, null);
        ShortLink second = collisions.service.create(null, URL, null);
        assertEquals(6, first.getCode().length());
        assertEquals(7, second.getCode().length());
    }

    @Test
    void blocksLinkAfterClickLimitAndNotifiesOwner() {
        ShortLink link = service.create(null, URL, 2);
        String shortUrl = service.shortUrl(link);
        assertEquals(URL, service.resolve(shortUrl));
        assertEquals(URL, service.resolve(shortUrl));
        assertThrows(LinkLimitExceededException.class, () -> service.resolve(shortUrl));
        assertThrows(LinkLimitExceededException.class, () -> service.resolve(link.getCode()));
        assertEquals(2, link.getClicks());
        List<Notification> notifications = ctx.notifications.pull(link.getOwnerId());
        assertEquals(1, notifications.size());
        assertEquals(NotificationType.LIMIT_EXHAUSTED, notifications.get(0).type());
        assertTrue(notifications.get(0).message().contains(shortUrl));
    }

    @Test
    void countsClicksExactlyUnderConcurrency() throws InterruptedException {
        ShortLink link = service.create(null, URL, 50);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger blocked = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 200; i++) {
            pool.submit(() -> {
                try {
                    service.resolve(link.getCode());
                    success.incrementAndGet();
                } catch (LinkLimitExceededException e) {
                    blocked.incrementAndGet();
                }
            });
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(50, success.get());
        assertEquals(150, blocked.get());
        assertEquals(50, link.getClicks());
    }

    @Test
    void expiredLinkIsDeletedOnAccessAndOwnerNotified() {
        ShortLink link = service.create(null, URL, null);
        ctx.clock.advance(TestContext.TTL);
        assertThrows(LinkExpiredException.class, () -> service.resolve(link.getCode()));
        assertTrue(ctx.repository.findByCode(link.getCode()).isEmpty());
        assertThrows(LinkNotFoundException.class, () -> service.resolve(link.getCode()));
        List<Notification> notifications = ctx.notifications.pull(link.getOwnerId());
        assertEquals(1, notifications.size());
        assertEquals(NotificationType.EXPIRED, notifications.get(0).type());
    }

    @Test
    void removeExpiredDeletesOnlyStaleLinksForHourTtl() {
        TestContext hourly = new TestContext(Duration.ofHours(1));
        ShortLink old = hourly.service.create(null, URL, null);
        hourly.clock.advance(Duration.ofMinutes(30));
        ShortLink fresh = hourly.service.create(old.getOwnerId(), URL, null);
        hourly.clock.advance(Duration.ofMinutes(31));
        assertEquals(1, hourly.service.removeExpired());
        assertTrue(hourly.repository.findByCode(old.getCode()).isEmpty());
        assertTrue(hourly.repository.findByCode(fresh.getCode()).isPresent());
        hourly.clock.advance(Duration.ofMinutes(30));
        assertEquals(1, hourly.service.removeExpired());
        assertEquals(0, hourly.service.removeExpired());
        assertEquals(2, hourly.notifications.pull(old.getOwnerId()).size());
    }

    @Test
    void onlyOwnerCanEditOrDelete() {
        ShortLink link = service.create(null, URL, 5);
        UUID stranger = service.create(null, URL, null).getOwnerId();
        assertThrows(AccessDeniedException.class, () -> service.updateMaxClicks(stranger, link.getCode(), 100));
        assertThrows(AccessDeniedException.class, () -> service.delete(stranger, link.getCode()));
        assertThrows(AccessDeniedException.class, () -> service.delete(null, link.getCode()));
        assertThrows(AccessDeniedException.class, () -> service.getOwnedLink(stranger, link.getCode()));
        assertEquals(5, link.getMaxClicks());
        service.delete(link.getOwnerId(), service.shortUrl(link));
        assertThrows(LinkNotFoundException.class, () -> service.resolve(link.getCode()));
    }

    @Test
    void ownerCanRaiseLimitToUnblockLink() {
        ShortLink link = service.create(null, URL, 1);
        service.resolve(link.getCode());
        assertThrows(LinkLimitExceededException.class, () -> service.resolve(link.getCode()));
        service.updateMaxClicks(link.getOwnerId(), link.getCode(), 3);
        assertEquals(URL, service.resolve(link.getCode()));
        assertEquals(2, link.getClicks());
    }

    @Test
    void validatesLimitBoundaries() {
        assertThrows(ValidationException.class, () -> service.create(null, URL, 0));
        assertThrows(ValidationException.class, () -> service.create(null, URL, 1001));
        ShortLink link = service.create(null, URL, 3);
        service.resolve(link.getCode());
        service.resolve(link.getCode());
        UUID owner = link.getOwnerId();
        assertThrows(ValidationException.class, () -> service.updateMaxClicks(owner, link.getCode(), 1));
        assertThrows(ValidationException.class, () -> service.updateMaxClicks(owner, link.getCode(), -1));
        assertEquals(3, link.getMaxClicks());
    }

    @Test
    void rejectsUnknownUserAndInvalidUrl() {
        assertThrows(ValidationException.class, () -> service.create(UUID.randomUUID(), URL, null));
        assertThrows(InvalidUrlException.class, () -> service.create(null, "not a url", null));
    }

    @Test
    void extractsCodeFromDifferentInputForms() {
        assertEquals("AbC123", service.extractCode("clck.ru/AbC123"));
        assertEquals("AbC123", service.extractCode("https://clck.ru/AbC123/"));
        assertEquals("AbC123", service.extractCode("AbC123"));
        assertEquals("AbC123", service.extractCode("http://CLCK.RU/AbC123?utm=1"));
        assertThrows(LinkNotFoundException.class, () -> service.extractCode("clck.ru/<script>"));
        assertThrows(ValidationException.class, () -> service.extractCode(" "));
        assertThrows(LinkNotFoundException.class, () -> service.resolve("clck.ru/zzzzzz"));
    }

    @Test
    void generatesManyUniqueCodes() {
        Set<String> codes = new HashSet<>();
        UUID owner = service.create(null, URL, null).getOwnerId();
        for (int i = 0; i < 2000; i++) {
            codes.add(service.create(owner, URL, null).getCode());
        }
        assertEquals(2000, codes.size());
    }
}
