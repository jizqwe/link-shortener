package ru.promoit.shortener.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.promoit.shortener.core.exception.InvalidUrlException;

class UrlValidatorTest {

    private final UrlValidator validator = new UrlValidator(100);

    @Test
    void acceptsHttpsUrl() {
        assertEquals("https://www.baeldung.com/java-9-http-client",
                validator.normalize("  https://www.baeldung.com/java-9-http-client "));
    }

    @Test
    void addsHttpsWhenSchemeMissing() {
        assertEquals("https://ru.stackoverflow.com", validator.normalize("ru.stackoverflow.com"));
    }

    @Test
    void acceptsLocalhost() {
        assertEquals("http://localhost:8080/path", validator.normalize("http://localhost:8080/path"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "ftp://example.com", "https://", "https://exa mple.com", "http://nodot",
        "https://exa^mple.com", "javascript://alert(1)"})
    void rejectsInvalidUrls(String url) {
        assertThrows(InvalidUrlException.class, () -> validator.normalize(url));
    }

    @Test
    void rejectsTooLongUrl() {
        String url = "https://example.com/" + "a".repeat(100);
        assertThrows(InvalidUrlException.class, () -> validator.normalize(url));
    }
}
