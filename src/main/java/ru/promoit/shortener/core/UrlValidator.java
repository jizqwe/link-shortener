package ru.promoit.shortener.core;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;
import ru.promoit.shortener.core.exception.InvalidUrlException;

public final class UrlValidator {

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    private final int maxLength;

    public UrlValidator(int maxLength) {
        if (maxLength <= 0) {
            throw new IllegalArgumentException("maxLength must be positive");
        }
        this.maxLength = maxLength;
    }

    public String normalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new InvalidUrlException("URL не может быть пустым.");
        }
        String candidate = rawUrl.trim();
        if (candidate.length() > maxLength) {
            throw new InvalidUrlException("URL слишком длинный: максимум " + maxLength + " символов.");
        }
        if (candidate.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidUrlException("URL не должен содержать пробелов.");
        }
        if (!candidate.contains("://")) {
            candidate = "https://" + candidate;
        }
        URI uri = parse(candidate);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!ALLOWED_SCHEMES.contains(scheme)) {
            throw new InvalidUrlException("Поддерживаются только протоколы http и https.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new InvalidUrlException("В URL не указан корректный адрес сайта: " + rawUrl.trim());
        }
        if (!host.contains(".") && !"localhost".equalsIgnoreCase(host)) {
            throw new InvalidUrlException("Некорректное доменное имя: " + host);
        }
        return uri.toString();
    }

    private static URI parse(String candidate) {
        try {
            return new URI(candidate);
        } catch (URISyntaxException e) {
            throw new InvalidUrlException("Некорректный URL: " + candidate);
        }
    }
}
