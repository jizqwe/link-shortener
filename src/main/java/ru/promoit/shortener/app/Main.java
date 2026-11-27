package ru.promoit.shortener.app;

import java.io.BufferedReader;
import java.io.Console;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import ru.promoit.shortener.core.LinkService;
import ru.promoit.shortener.core.UserRegistry;
import ru.promoit.shortener.infra.AppConfig;
import ru.promoit.shortener.infra.DesktopBrowserOpener;
import ru.promoit.shortener.infra.ExpirationScheduler;
import ru.promoit.shortener.infra.InMemoryLinkRepository;
import ru.promoit.shortener.infra.InMemoryNotificationService;
import ru.promoit.shortener.infra.RandomShortCodeGenerator;
import ru.promoit.shortener.ui.ConsoleUi;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Path configPath = Path.of(args.length > 0 ? args[0] : System.getProperty("config", "shortener.properties"));
        AppConfig config;
        try {
            config = AppConfig.load(configPath);
        } catch (AppConfig.ConfigException e) {
            System.err.println("Ошибка конфигурации: " + e.getMessage());
            System.exit(1);
            return;
        }
        Clock clock = Clock.systemDefaultZone();
        InMemoryNotificationService notifications = new InMemoryNotificationService();
        LinkService linkService = new LinkService(new InMemoryLinkRepository(), new RandomShortCodeGenerator(),
                notifications, new UserRegistry(), config.shortener(), clock);
        Charset charset = consoleCharset();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, charset));
        PrintStream out = new PrintStream(System.out, true, charset);
        try (ExpirationScheduler scheduler = new ExpirationScheduler(linkService, config.cleanupInterval())) {
            scheduler.start();
            new ConsoleUi(linkService, notifications, new DesktopBrowserOpener(), in, out, ZoneId.systemDefault())
                    .run();
        }
    }

    private static Charset consoleCharset() {
        Console console = System.console();
        return console != null ? console.charset() : Charset.defaultCharset();
    }
}
