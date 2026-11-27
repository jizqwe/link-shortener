package ru.promoit.shortener.core;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import ru.promoit.shortener.core.exception.AccessDeniedException;
import ru.promoit.shortener.core.exception.LinkExpiredException;
import ru.promoit.shortener.core.exception.LinkLimitExceededException;
import ru.promoit.shortener.core.exception.LinkNotFoundException;
import ru.promoit.shortener.core.exception.ValidationException;
import ru.promoit.shortener.core.port.LinkRepository;
import ru.promoit.shortener.core.port.NotificationService;
import ru.promoit.shortener.core.port.ShortCodeGenerator;
import ru.promoit.shortener.domain.ClickOutcome;
import ru.promoit.shortener.domain.Notification;
import ru.promoit.shortener.domain.NotificationType;
import ru.promoit.shortener.domain.ShortLink;

public final class LinkService {

    private static final int ATTEMPTS_PER_LENGTH = 10;
    private static final int MAX_EXTRA_LENGTH = 5;
    private static final Pattern CODE_PATTERN = Pattern.compile("[0-9A-Za-z]+");

    private final LinkRepository repository;
    private final ShortCodeGenerator codeGenerator;
    private final NotificationService notifications;
    private final UserRegistry users;
    private final UrlValidator urlValidator;
    private final ShortenerSettings settings;
    private final Clock clock;
    private final String baseHost;

    public LinkService(LinkRepository repository, ShortCodeGenerator codeGenerator,
                       NotificationService notifications, UserRegistry users,
                       ShortenerSettings settings, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.codeGenerator = Objects.requireNonNull(codeGenerator, "codeGenerator");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
        this.users = Objects.requireNonNull(users, "users");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.urlValidator = new UrlValidator(settings.maxUrlLength());
        this.baseHost = stripScheme(settings.baseUrl());
    }

    public ShortLink create(UUID ownerId, String url, Integer maxClicks) {
        String normalizedUrl = urlValidator.normalize(url);
        int limit = maxClicks == null ? settings.defaultMaxClicks() : validateLimit(maxClicks);
        UUID owner = ownerId == null ? users.register() : requireKnownUser(ownerId);
        Instant now = clock.instant();
        Instant expiresAt = now.plus(settings.linkTtl());
        for (int extra = 0; extra <= MAX_EXTRA_LENGTH; extra++) {
            int length = settings.codeLength() + extra;
            for (int attempt = 0; attempt < ATTEMPTS_PER_LENGTH; attempt++) {
                ShortLink link = new ShortLink(codeGenerator.generate(length), normalizedUrl, owner, now,
                        expiresAt, limit);
                if (repository.saveIfAbsent(link)) {
                    return link;
                }
            }
        }
        throw new IllegalStateException("Не удалось сгенерировать уникальный код ссылки");
    }

    public String resolve(String shortLink) {
        String code = extractCode(shortLink);
        ShortLink link = repository.findByCode(code).orElseThrow(() -> new LinkNotFoundException(shortLink));
        ClickOutcome outcome = link.tryClick(clock.instant());
        if (outcome == ClickOutcome.EXPIRED) {
            expire(link);
            throw new LinkExpiredException(shortUrl(link));
        }
        if (outcome == ClickOutcome.LIMIT_EXCEEDED) {
            throw new LinkLimitExceededException(shortUrl(link), link.getMaxClicks());
        }
        if (outcome == ClickOutcome.ACCEPTED_LAST) {
            notifyOwner(link, NotificationType.LIMIT_EXHAUSTED,
                    "Лимит переходов (" + link.getMaxClicks() + ") по ссылке " + shortUrl(link)
                            + " исчерпан, ссылка заблокирована. Увеличьте лимит командой limit или создайте новую"
                            + " ссылку командой create.");
        }
        return link.getOriginalUrl();
    }

    public List<ShortLink> listLinks(UUID ownerId) {
        if (ownerId == null) {
            return List.of();
        }
        removeExpired();
        return repository.findByOwner(ownerId).stream()
                .sorted(Comparator.comparing(ShortLink::getCreatedAt).thenComparing(ShortLink::getCode))
                .toList();
    }

    public ShortLink getOwnedLink(UUID requesterId, String shortLink) {
        ShortLink link = requireOwned(requesterId, shortLink);
        if (link.isExpired(clock.instant())) {
            expire(link);
            throw new LinkExpiredException(shortUrl(link));
        }
        return link;
    }

    public ShortLink updateMaxClicks(UUID requesterId, String shortLink, int newMaxClicks) {
        ShortLink link = getOwnedLink(requesterId, shortLink);
        validateLimit(newMaxClicks);
        if (newMaxClicks < link.getClicks()) {
            throw new ValidationException("Новый лимит (" + newMaxClicks + ") меньше уже совершённых переходов ("
                    + link.getClicks() + ").");
        }
        try {
            link.changeMaxClicks(newMaxClicks);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Новый лимит меньше уже совершённых переходов (" + link.getClicks() + ").");
        }
        return link;
    }

    public void delete(UUID requesterId, String shortLink) {
        ShortLink link = requireOwned(requesterId, shortLink);
        if (!repository.delete(link.getCode())) {
            throw new LinkNotFoundException(shortLink);
        }
    }

    public int removeExpired() {
        Instant now = clock.instant();
        int removed = 0;
        for (ShortLink link : repository.findAll()) {
            if (link.isExpired(now) && expire(link)) {
                removed++;
            }
        }
        return removed;
    }

    public boolean isKnownUser(UUID userId) {
        return users.exists(userId);
    }

    public String shortUrl(ShortLink link) {
        return shortUrl(link.getCode());
    }

    public String shortUrl(String code) {
        return settings.baseUrl() + "/" + code;
    }

    public String extractCode(String shortLink) {
        if (shortLink == null || shortLink.isBlank()) {
            throw new ValidationException("Укажите короткую ссылку.");
        }
        String value = stripScheme(shortLink.trim());
        int queryIndex = indexOfAny(value, '?', '#');
        if (queryIndex >= 0) {
            value = value.substring(0, queryIndex);
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        if (value.regionMatches(true, 0, baseHost + "/", 0, baseHost.length() + 1)) {
            value = value.substring(baseHost.length() + 1);
        } else if (value.contains("/")) {
            value = value.substring(value.lastIndexOf('/') + 1);
        }
        if (!CODE_PATTERN.matcher(value).matches()) {
            throw new LinkNotFoundException(shortLink.trim());
        }
        return value;
    }

    public boolean looksLikeShortLink(String input) {
        if (input == null) {
            return false;
        }
        String value = stripScheme(input.trim());
        return value.regionMatches(true, 0, baseHost + "/", 0, baseHost.length() + 1);
    }

    private boolean expire(ShortLink link) {
        if (!repository.delete(link.getCode())) {
            return false;
        }
        notifyOwner(link, NotificationType.EXPIRED,
                "Срок действия ссылки " + shortUrl(link) + " (" + link.getOriginalUrl()
                        + ") истёк, ссылка удалена. Создайте новую ссылку командой create.");
        return true;
    }

    private void notifyOwner(ShortLink link, NotificationType type, String message) {
        notifications.publish(new Notification(link.getOwnerId(), clock.instant(), type, message));
    }

    private ShortLink requireOwned(UUID requesterId, String shortLink) {
        String code = extractCode(shortLink);
        ShortLink link = repository.findByCode(code).orElseThrow(() -> new LinkNotFoundException(shortLink));
        if (requesterId == null || !link.isOwnedBy(requesterId)) {
            throw new AccessDeniedException(shortUrl(link));
        }
        return link;
    }

    private UUID requireKnownUser(UUID userId) {
        if (!users.exists(userId)) {
            throw new ValidationException("Пользователь " + userId + " не найден.");
        }
        return userId;
    }

    private int validateLimit(int maxClicks) {
        if (maxClicks < 1 || maxClicks > settings.maxClicksLimit()) {
            throw new ValidationException("Лимит переходов должен быть от 1 до " + settings.maxClicksLimit() + ".");
        }
        return maxClicks;
    }

    private static String stripScheme(String value) {
        int index = value.indexOf("://");
        return index >= 0 ? value.substring(index + 3) : value;
    }

    private static int indexOfAny(String value, char first, char second) {
        int a = value.indexOf(first);
        int b = value.indexOf(second);
        if (a < 0) {
            return b;
        }
        if (b < 0) {
            return a;
        }
        return Math.min(a, b);
    }
}
