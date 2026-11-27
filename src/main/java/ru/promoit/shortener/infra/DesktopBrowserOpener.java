package ru.promoit.shortener.infra;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import ru.promoit.shortener.core.exception.BrowserException;
import ru.promoit.shortener.core.port.BrowserOpener;

public final class DesktopBrowserOpener implements BrowserOpener {

    @Override
    public void open(String url) {
        if (GraphicsEnvironment.isHeadless() || !Desktop.isDesktopSupported()
                || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            throw new BrowserException("Открытие браузера не поддерживается в этом окружении.");
        }
        try {
            Desktop.getDesktop().browse(new URI(url));
        } catch (URISyntaxException e) {
            throw new BrowserException("Некорректный адрес: " + url, e);
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            throw new BrowserException("Не удалось открыть браузер: " + e.getMessage(), e);
        }
    }
}
