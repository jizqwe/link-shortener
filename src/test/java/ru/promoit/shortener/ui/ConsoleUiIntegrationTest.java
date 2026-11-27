package ru.promoit.shortener.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import ru.promoit.shortener.core.exception.BrowserException;
import ru.promoit.shortener.support.FakeBrowser;
import ru.promoit.shortener.support.TestContext;

class ConsoleUiIntegrationTest {

    private final AtomicInteger counter = new AtomicInteger();
    private final TestContext ctx = new TestContext(TestContext.TTL,
            length -> String.format("C%0" + (length - 1) + "d", counter.incrementAndGet()));
    private final FakeBrowser browser = new FakeBrowser();
    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private final PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);
    private final ConsoleUi ui = new ConsoleUi(ctx.service, ctx.notifications, browser,
            new BufferedReader(new StringReader("")), out, ZoneOffset.UTC);

    private String output() {
        String text = buffer.toString(StandardCharsets.UTF_8);
        buffer.reset();
        return text;
    }

    @Test
    void fullScenarioWithLimitAndRedirect() {
        ui.execute("create https://www.baeldung.com/java-9-http-client 2");
        String created = output();
        assertTrue(created.contains("Вам присвоен UUID"));
        assertTrue(created.contains("Короткая ссылка: clck.ru/C00001"));
        ui.execute("open clck.ru/C00001");
        ui.execute("clck.ru/C00001");
        assertEquals(List.of("https://www.baeldung.com/java-9-http-client",
                "https://www.baeldung.com/java-9-http-client"), browser.opened());
        output();
        ui.execute("open clck.ru/C00001");
        assertTrue(output().contains("Лимит переходов (2)"));
        assertEquals(2, browser.opened().size());
        ui.execute("notifications");
        assertTrue(output().contains("[Уведомление"));
    }

    @Test
    void differentUsersAreIsolated() {
        ui.execute("create https://example.com");
        String alice = ui.currentUser().toString();
        ui.execute("logout");
        ui.execute("create https://example.com");
        output();
        ui.execute("delete clck.ru/C00001");
        assertTrue(output().contains("Нет доступа"));
        ui.execute("limit clck.ru/C00001 50");
        assertTrue(output().contains("Нет доступа"));
        ui.execute("login " + alice);
        ui.execute("limit clck.ru/C00001 50");
        assertTrue(output().contains("изменён: 50"));
        ui.execute("list");
        String list = output();
        assertTrue(list.contains("clck.ru/C00001"));
        assertFalse(list.contains("clck.ru/C00002"));
    }

    @Test
    void interactiveLoopShowsNotificationBeforeNextPrompt() {
        ConsoleUi scripted = new ConsoleUi(ctx.service, ctx.notifications, browser,
                new BufferedReader(new StringReader("create https://example.com 1\nopen clck.ru/C00001\nexit\n")),
                out, ZoneOffset.UTC);
        scripted.run();
        String text = output();
        int redirect = text.indexOf("Переход: https://example.com");
        int notification = text.indexOf("[Уведомление");
        assertTrue(redirect >= 0);
        assertTrue(notification > redirect);
        assertTrue(text.contains("До встречи!"));
    }

    @Test
    void notifiesOwnerAboutExpiredLink() {
        ui.execute("create https://example.com");
        output();
        ctx.clock.advance(TestContext.TTL.plus(Duration.ofSeconds(1)));
        assertEquals(1, ctx.service.removeExpired());
        ui.execute("notifications");
        assertTrue(output().contains("Срок действия ссылки clck.ru/C00001"));
        ui.execute("open clck.ru/C00001");
        assertTrue(output().contains("не найдена"));
        ui.execute("login not-a-uuid");
        assertTrue(output().contains("Некорректный UUID"));
    }

    @Test
    void friendlyErrorsForBadInput() {
        ui.execute("create");
        assertTrue(output().contains("Использование: create <url> [лимит]"));
        ui.execute("create https://example.com много");
        assertTrue(output().contains("Ожидалось целое число"));
        ui.execute("create ftp://example.com");
        assertTrue(output().contains("http и https"));
        ui.execute("foo");
        assertTrue(output().contains("Неизвестная команда"));
        ui.execute("open clck.ru/nothing");
        assertTrue(output().contains("не найдена"));
        ui.execute("help");
        assertTrue(output().contains("Доступные команды"));
    }

    @Test
    void printsUrlWhenBrowserUnavailable() {
        ConsoleUi headless = new ConsoleUi(ctx.service, ctx.notifications, url -> {
            throw new BrowserException("Браузер недоступен.");
        }, new BufferedReader(new StringReader("")), out, ZoneOffset.UTC);
        headless.execute("create https://example.com");
        output();
        headless.execute("open clck.ru/C00001");
        assertTrue(output().contains("Откройте адрес вручную: https://example.com"));
    }
}
