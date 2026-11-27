package ru.promoit.shortener.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsDefaultsFromClasspath() {
        AppConfig config = AppConfig.load(tempDir.resolve("missing.properties"));
        assertEquals("clck.ru", config.shortener().baseUrl());
        assertEquals(Duration.ofDays(1), config.shortener().linkTtl());
        assertEquals(10, config.shortener().defaultMaxClicks());
        assertEquals(1000, config.shortener().maxClicksLimit());
        assertEquals(Duration.ofSeconds(60), config.cleanupInterval());
    }

    @Test
    void externalFileOverridesDefaults() throws IOException {
        Path file = tempDir.resolve("shortener.properties");
        Files.writeString(file, "link.ttl.seconds=3600\nlink.default-max-clicks=3\nshortener.base-url=go.test/\n",
                StandardCharsets.UTF_8);
        AppConfig config = AppConfig.load(file);
        assertEquals(Duration.ofHours(1), config.shortener().linkTtl());
        assertEquals(3, config.shortener().defaultMaxClicks());
        assertEquals("go.test", config.shortener().baseUrl());
    }

    @Test
    void rejectsInvalidNumbers() {
        Properties properties = defaults();
        properties.setProperty(AppConfig.TTL_SECONDS, "abc");
        assertThrows(AppConfig.ConfigException.class, () -> AppConfig.fromProperties(properties));
    }

    @Test
    void rejectsInconsistentLimits() {
        Properties properties = defaults();
        properties.setProperty(AppConfig.DEFAULT_MAX_CLICKS, "5000");
        assertThrows(AppConfig.ConfigException.class, () -> AppConfig.fromProperties(properties));
    }

    @Test
    void rejectsMissingParameter() {
        Properties properties = defaults();
        properties.remove(AppConfig.BASE_URL);
        assertThrows(AppConfig.ConfigException.class, () -> AppConfig.fromProperties(properties));
    }

    private static Properties defaults() {
        Properties properties = new Properties();
        properties.setProperty(AppConfig.BASE_URL, "clck.ru");
        properties.setProperty(AppConfig.CODE_LENGTH, "6");
        properties.setProperty(AppConfig.TTL_SECONDS, "86400");
        properties.setProperty(AppConfig.DEFAULT_MAX_CLICKS, "10");
        properties.setProperty(AppConfig.MAX_CLICKS_LIMIT, "1000");
        properties.setProperty(AppConfig.MAX_URL_LENGTH, "2048");
        properties.setProperty(AppConfig.CLEANUP_INTERVAL_SECONDS, "60");
        return properties;
    }
}
