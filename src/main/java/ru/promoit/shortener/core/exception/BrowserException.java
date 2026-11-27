package ru.promoit.shortener.core.exception;

public class BrowserException extends ShortenerException {

    public BrowserException(String message) {
        super(message);
    }

    public BrowserException(String message, Throwable cause) {
        super(message, cause);
    }
}
