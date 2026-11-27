package ru.promoit.shortener.core.exception;

public class LinkNotFoundException extends ShortenerException {

    public LinkNotFoundException(String link) {
        super("Ссылка " + link + " не найдена. Возможно, она была удалена или срок её действия истёк.");
    }
}
