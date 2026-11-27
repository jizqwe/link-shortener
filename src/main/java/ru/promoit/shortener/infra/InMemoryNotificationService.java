package ru.promoit.shortener.infra;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Logger;
import ru.promoit.shortener.core.port.NotificationService;
import ru.promoit.shortener.domain.Notification;

public final class InMemoryNotificationService implements NotificationService {

    private static final Logger LOG = Logger.getLogger(InMemoryNotificationService.class.getName());

    private final Map<UUID, Queue<Notification>> inbox = new ConcurrentHashMap<>();

    @Override
    public void publish(Notification notification) {
        inbox.computeIfAbsent(notification.userId(), id -> new ConcurrentLinkedQueue<>()).add(notification);
        LOG.fine(() -> "Notification for " + notification.userId() + ": " + notification.message());
    }

    @Override
    public List<Notification> pull(UUID userId) {
        if (userId == null) {
            return List.of();
        }
        Queue<Notification> queue = inbox.get(userId);
        if (queue == null) {
            return List.of();
        }
        List<Notification> result = new ArrayList<>();
        Notification next;
        while ((next = queue.poll()) != null) {
            result.add(next);
        }
        return result;
    }
}
