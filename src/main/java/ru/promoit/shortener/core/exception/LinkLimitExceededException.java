package ru.promoit.shortener.core.exception;

public class LinkLimitExceededException extends ShortenerException {

    public LinkLimitExceededException(String link, int maxClicks) {
        super("Лимит переходов (" + maxClicks + ") по ссылке " + link
                + " исчерпан, ссылка недоступна. Создайте новую командой: create <url>");
    }
}
