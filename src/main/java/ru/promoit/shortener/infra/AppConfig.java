package ru.promoit.shortener.infra;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import ru.promoit.shortener.core.ShortenerSettings;

public record AppConfig(ShortenerSettings shortener, Duration cleanupInterval) {

    public static final String DEFAULT_RESOURCE = "/application.properties";
    public static final String BASE_URL = "shortener.base-url";
    public static final String CODE_LENGTH = "shortener.code-length";
    public static final String TTL_SECONDS = "link.ttl.seconds";
    public static final String DEFAULT_MAX_CLICKS = "link.default-max-clicks";
    public static final String MAX_CLICKS_LIMIT = "link.max-clicks-limit";
    public static final String MAX_URL_LENGTH = "url.max-length";
    public static final String CLEANUP_INTERVAL_SECONDS = "cleanup.interval.seconds";

    public static AppConfig load(Path externalFile) {
        Properties properties = loadDefaults();
        if (externalFile != null && Files.isRegularFile(externalFile)) {
            try (Reader reader = Files.newBufferedReader(externalFile, StandardCharsets.UTF_8)) {
                Properties external = new Properties();
                external.load(reader);
                properties.putAll(external);
            } catch (IOException e) {
                throw new ConfigException("Не удалось прочитать файл конфигурации " + externalFile, e);
            }
        }
        return fromProperties(properties);
    }

    public static AppConfig fromProperties(Properties properties) {
        try {
            ShortenerSettings settings = new ShortenerSettings(
                    required(properties, BASE_URL),
                    intValue(properties, CODE_LENGTH),
                    Duration.ofSeconds(longValue(properties, TTL_SECONDS)),
                    intValue(properties, DEFAULT_MAX_CLICKS),
                    intValue(properties, MAX_CLICKS_LIMIT),
                    intValue(properties, MAX_URL_LENGTH));
            long cleanup = longValue(properties, CLEANUP_INTERVAL_SECONDS);
            if (cleanup <= 0) {
                throw new ConfigException("Параметр " + CLEANUP_INTERVAL_SECONDS + " должен быть положительным");
            }
            return new AppConfig(settings, Duration.ofSeconds(cleanup));
        } catch (IllegalArgumentException e) {
            if (e instanceof ConfigException) {
                throw e;
            }
            throw new ConfigException("Некорректная конфигурация: " + e.getMessage(), e);
        }
    }

    private static Properties loadDefaults() {
        Properties properties = new Properties();
        try (InputStream stream = AppConfig.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (stream == null) {
                throw new ConfigException("Не найден ресурс " + DEFAULT_RESOURCE);
            }
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new ConfigException("Не удалось прочитать " + DEFAULT_RESOURCE, e);
        }
        return properties;
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new ConfigException("Не задан параметр " + key);
        }
        return value.trim();
    }

    private static int intValue(Properties properties, String key) {
        try {
            return Integer.parseInt(required(properties, key));
        } catch (NumberFormatException e) {
            throw new ConfigException("Параметр " + key + " должен быть целым числом", e);
        }
    }

    private static long longValue(Properties properties, String key) {
        try {
            return Long.parseLong(required(properties, key));
        } catch (NumberFormatException e) {
            throw new ConfigException("Параметр " + key + " должен быть целым числом", e);
        }
    }

    public static final class ConfigException extends IllegalArgumentException {

        public ConfigException(String message) {
            super(message);
        }

        public ConfigException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
