package ru.promoit.shortener.support;

import java.time.Duration;
import java.time.Instant;
import ru.promoit.shortener.core.LinkService;
import ru.promoit.shortener.core.ShortenerSettings;
import ru.promoit.shortener.core.UserRegistry;
import ru.promoit.shortener.core.port.ShortCodeGenerator;
import ru.promoit.shortener.infra.InMemoryLinkRepository;
import ru.promoit.shortener.infra.InMemoryNotificationService;
import ru.promoit.shortener.infra.RandomShortCodeGenerator;

public final class TestContext {

    public static final Duration TTL = Duration.ofHours(24);

    public final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
    public final InMemoryLinkRepository repository = new InMemoryLinkRepository();
    public final InMemoryNotificationService notifications = new InMemoryNotificationService();
    public final UserRegistry users = new UserRegistry();
    public final ShortenerSettings settings;
    public final LinkService service;

    public TestContext() {
        this(TTL, new RandomShortCodeGenerator());
    }

    public TestContext(Duration ttl) {
        this(ttl, new RandomShortCodeGenerator());
    }

    public TestContext(Duration ttl, ShortCodeGenerator generator) {
        this.settings = new ShortenerSettings("clck.ru", 6, ttl, 10, 1000, 2048);
        this.service = new LinkService(repository, generator, notifications, users, settings, clock);
    }
}
