package ru.promoit.shortener.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import ru.promoit.shortener.core.LinkService;
import ru.promoit.shortener.core.exception.BrowserException;
import ru.promoit.shortener.core.exception.ShortenerException;
import ru.promoit.shortener.core.exception.ValidationException;
import ru.promoit.shortener.core.port.BrowserOpener;
import ru.promoit.shortener.core.port.NotificationService;
import ru.promoit.shortener.domain.Notification;
import ru.promoit.shortener.domain.ShortLink;

public final class ConsoleUi {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final String EXAMPLE_CODE = "3DZHeG";

    private final LinkService linkService;
    private final NotificationService notifications;
    private final BrowserOpener browser;
    private final BufferedReader in;
    private final PrintStream out;
    private final ZoneId zone;
    private final Map<String, Command> commands = new LinkedHashMap<>();
    private final Map<String, String> aliases = Map.of(
            "shorten", "create",
            "edit", "limit",
            "rm", "delete",
            "quit", "exit",
            "?", "help");
    private UUID currentUser;
    private boolean running;

    public ConsoleUi(LinkService linkService, NotificationService notifications, BrowserOpener browser,
                     BufferedReader in, PrintStream out, ZoneId zone) {
        this.linkService = Objects.requireNonNull(linkService, "linkService");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
        this.browser = Objects.requireNonNull(browser, "browser");
        this.in = Objects.requireNonNull(in, "in");
        this.out = Objects.requireNonNull(out, "out");
        this.zone = Objects.requireNonNull(zone, "zone");
        register("help", "", "показать список команд", args -> printHelp());
        register("create", "<url> [лимит]", "сократить ссылку, лимит переходов необязателен", this::create);
        register("open", "<короткая ссылка>", "перейти по короткой ссылке в браузере", this::open);
        register("list", "", "показать все ваши ссылки", args -> list());
        register("info", "<короткая ссылка>", "подробности о вашей ссылке", this::info);
        register("limit", "<короткая ссылка> <лимит>", "изменить лимит переходов вашей ссылки", this::limit);
        register("delete", "<короткая ссылка>", "удалить вашу ссылку", this::delete);
        register("whoami", "", "показать ваш UUID", args -> whoami());
        register("login", "<uuid>", "переключиться на пользователя по UUID", this::login);
        register("logout", "", "выйти; следующая ссылка создаст нового пользователя", args -> logout());
        register("notifications", "", "показать новые уведомления", args -> showNotifications(true));
        register("exit", "", "выйти из программы", args -> running = false);
    }

    public void run() {
        running = true;
        out.println("Сервис сокращения ссылок. Введите help для списка команд.");
        out.println("Чтобы перейти по ссылке, вставьте её или используйте open, например: open " + example());
        while (running) {
            showNotifications(false);
            out.print("> ");
            out.flush();
            String line = readLine();
            if (line == null) {
                break;
            }
            execute(line);
        }
        out.println("До встречи!");
    }

    public void execute(String line) {
        String trimmed = line.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        List<String> tokens = Arrays.asList(trimmed.split("\\s+"));
        String name = tokens.get(0).toLowerCase(Locale.ROOT);
        name = aliases.getOrDefault(name, name);
        Command command = commands.get(name);
        try {
            if (command != null) {
                command.handler().handle(tokens.subList(1, tokens.size()));
            } else if (linkService.looksLikeShortLink(trimmed)) {
                open(List.of(tokens.get(0)));
            } else {
                out.println("Неизвестная команда: " + tokens.get(0) + ". Введите help, чтобы увидеть список команд.");
            }
        } catch (ShortenerException e) {
            out.println("Ошибка: " + e.getMessage());
        } catch (RuntimeException e) {
            out.println("Непредвиденная ошибка: " + e.getMessage());
        }
    }

    public UUID currentUser() {
        return currentUser;
    }

    private void register(String name, String usage, String description, Handler handler) {
        commands.put(name, new Command(name, usage, description, handler));
    }

    private void printHelp() {
        out.println("Доступные команды:");
        for (Command command : commands.values()) {
            String signature = command.usage().isEmpty() ? command.name() : command.name() + " " + command.usage();
            out.printf("  %-42s %s%n", signature, command.description());
        }
        out.println("Примеры:");
        out.println("  create https://www.baeldung.com/java-9-http-client 5");
        out.println("  open " + example());
        out.println("  limit " + example() + " 20");
    }

    private void create(List<String> args) {
        if (args.isEmpty() || args.size() > 2) {
            throw new ValidationException("Использование: create <url> [лимит]");
        }
        Integer limit = args.size() == 2 ? parseInt(args.get(1)) : null;
        boolean newUser = currentUser == null;
        ShortLink link = linkService.create(currentUser, args.get(0), limit);
        if (newUser) {
            currentUser = link.getOwnerId();
            out.println("Вам присвоен UUID: " + currentUser);
            out.println("Сохраните его, чтобы управлять ссылками после смены пользователя: login " + currentUser);
        }
        out.println("Короткая ссылка: " + linkService.shortUrl(link));
        out.println("Исходный адрес: " + link.getOriginalUrl());
        out.println("Лимит переходов: " + link.getMaxClicks() + ", действует до " + format(link));
    }

    private void open(List<String> args) {
        requireArgs(args, 1, "open <короткая ссылка>");
        String target = linkService.resolve(args.get(0));
        out.println("Переход: " + target);
        try {
            browser.open(target);
        } catch (BrowserException e) {
            out.println(e.getMessage() + " Откройте адрес вручную: " + target);
        }
    }

    private void list() {
        if (currentUser == null) {
            out.println("У вас пока нет ссылок. Создайте первую: create <url>");
            return;
        }
        List<ShortLink> links = linkService.listLinks(currentUser);
        if (links.isEmpty()) {
            out.println("У вас нет активных ссылок.");
            return;
        }
        out.println("Ваши ссылки (" + links.size() + "):");
        for (ShortLink link : links) {
            out.printf("  %s -> %s | переходы %d/%d%s | до %s%n",
                    linkService.shortUrl(link), link.getOriginalUrl(), link.getClicks(), link.getMaxClicks(),
                    link.isLimitReached() ? " (заблокирована)" : "", format(link));
        }
    }

    private void info(List<String> args) {
        requireArgs(args, 1, "info <короткая ссылка>");
        ShortLink link = linkService.getOwnedLink(currentUser, args.get(0));
        out.println("Короткая ссылка: " + linkService.shortUrl(link));
        out.println("Исходный адрес: " + link.getOriginalUrl());
        out.println("Переходы: " + link.getClicks() + " из " + link.getMaxClicks()
                + " (осталось " + link.getRemainingClicks() + ")");
        out.println("Статус: " + (link.isLimitReached() ? "заблокирована, лимит исчерпан" : "активна"));
        out.println("Создана: " + TIME_FORMAT.format(link.getCreatedAt().atZone(zone)));
        out.println("Действует до: " + format(link));
    }

    private void limit(List<String> args) {
        requireArgs(args, 2, "limit <короткая ссылка> <лимит>");
        ShortLink link = linkService.updateMaxClicks(currentUser, args.get(0), parseInt(args.get(1)));
        out.println("Лимит ссылки " + linkService.shortUrl(link) + " изменён: " + link.getMaxClicks()
                + " (использовано " + link.getClicks() + ")");
    }

    private void delete(List<String> args) {
        requireArgs(args, 1, "delete <короткая ссылка>");
        linkService.delete(currentUser, args.get(0));
        out.println("Ссылка удалена.");
    }

    private void whoami() {
        if (currentUser == null) {
            out.println("UUID ещё не присвоен: он будет создан при первом сокращении ссылки.");
        } else {
            out.println("Ваш UUID: " + currentUser);
        }
    }

    private void login(List<String> args) {
        requireArgs(args, 1, "login <uuid>");
        UUID id;
        try {
            id = UUID.fromString(args.get(0));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Некорректный UUID: " + args.get(0));
        }
        if (!linkService.isKnownUser(id)) {
            throw new ValidationException("Пользователь с UUID " + id + " не найден.");
        }
        currentUser = id;
        out.println("Вы вошли как " + id);
    }

    private void logout() {
        currentUser = null;
        out.println("Вы вышли. При следующем create будет создан новый пользователь.");
    }

    private void showNotifications(boolean explicit) {
        List<Notification> pending = notifications.pull(currentUser);
        if (pending.isEmpty()) {
            if (explicit) {
                out.println("Новых уведомлений нет.");
            }
            return;
        }
        for (Notification notification : pending) {
            out.println("[Уведомление " + TIME_FORMAT.format(notification.createdAt().atZone(zone)) + "] "
                    + notification.message());
        }
    }

    private String readLine() {
        try {
            return in.readLine();
        } catch (IOException e) {
            out.println("Ошибка чтения ввода: " + e.getMessage());
            return null;
        }
    }

    private String format(ShortLink link) {
        return TIME_FORMAT.format(link.getExpiresAt().atZone(zone));
    }

    private String example() {
        return linkService.shortUrl(EXAMPLE_CODE);
    }

    private static void requireArgs(List<String> args, int expected, String usage) {
        if (args.size() != expected) {
            throw new ValidationException("Использование: " + usage);
        }
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ValidationException("Ожидалось целое число, получено: " + value);
        }
    }

    @FunctionalInterface
    private interface Handler {
        void handle(List<String> args);
    }

    private record Command(String name, String usage, String description, Handler handler) {
    }
}
