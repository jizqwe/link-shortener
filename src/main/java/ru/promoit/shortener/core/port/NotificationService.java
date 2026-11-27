package ru.promoit.shortener.core.port;

import java.util.List;
import java.util.UUID;
import ru.promoit.shortener.domain.Notification;

public interface NotificationService {

    void publish(Notification notification);

    List<Notification> pull(UUID userId);
}
