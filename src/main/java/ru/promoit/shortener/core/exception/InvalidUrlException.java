package ru.promoit.shortener.core.exception;

public class InvalidUrlException extends ShortenerException {

    public InvalidUrlException(String message) {
        super(message);
    }
}
