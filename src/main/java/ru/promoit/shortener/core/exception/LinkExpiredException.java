package ru.promoit.shortener.core.exception;

public class LinkExpiredException extends ShortenerException {

    public LinkExpiredException(String link) {
        super("Срок действия ссылки " + link + " истёк, ссылка удалена. Создайте новую командой: create <url>");
    }
}
