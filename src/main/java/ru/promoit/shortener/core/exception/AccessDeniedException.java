package ru.promoit.shortener.core.exception;

public class AccessDeniedException extends ShortenerException {

    public AccessDeniedException(String link) {
        super("Нет доступа: управлять ссылкой " + link + " может только её создатель.");
    }
}
