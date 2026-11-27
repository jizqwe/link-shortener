package ru.promoit.shortener.core;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class UserRegistry {

    private final Set<UUID> users = ConcurrentHashMap.newKeySet();

    public UUID register() {
        UUID id;
        do {
            id = UUID.randomUUID();
        } while (!users.add(id));
        return id;
    }

    public boolean exists(UUID userId) {
        return userId != null && users.contains(userId);
    }
}
