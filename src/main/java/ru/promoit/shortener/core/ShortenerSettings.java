package ru.promoit.shortener.core;

import java.time.Duration;
import java.util.Objects;

public record ShortenerSettings(
        String baseUrl,
        int codeLength,
        Duration linkTtl,
        int defaultMaxClicks,
        int maxClicksLimit,
        int maxUrlLength) {

    public ShortenerSettings {
        Objects.requireNonNull(baseUrl, "baseUrl");
        Objects.requireNonNull(linkTtl, "linkTtl");
        baseUrl = stripTrailingSlash(baseUrl.trim());
        if (baseUrl.isEmpty()) {
            throw new IllegalArgumentException("baseUrl must not be empty");
        }
        if (codeLength < 4 || codeLength > 32) {
            throw new IllegalArgumentException("codeLength must be between 4 and 32");
        }
        if (linkTtl.isNegative() || linkTtl.isZero()) {
            throw new IllegalArgumentException("linkTtl must be positive");
        }
        if (maxClicksLimit <= 0) {
            throw new IllegalArgumentException("maxClicksLimit must be positive");
        }
        if (defaultMaxClicks <= 0 || defaultMaxClicks > maxClicksLimit) {
            throw new IllegalArgumentException("defaultMaxClicks must be between 1 and maxClicksLimit");
        }
        if (maxUrlLength < 16) {
            throw new IllegalArgumentException("maxUrlLength must be at least 16");
        }
    }

    private static String stripTrailingSlash(String value) {
        String result = value;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
