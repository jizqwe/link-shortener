package ru.promoit.shortener.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import ru.promoit.shortener.core.port.BrowserOpener;

public final class FakeBrowser implements BrowserOpener {

    private final List<String> opened = new CopyOnWriteArrayList<>();

    @Override
    public void open(String url) {
        opened.add(url);
    }

    public List<String> opened() {
        return opened;
    }
}
