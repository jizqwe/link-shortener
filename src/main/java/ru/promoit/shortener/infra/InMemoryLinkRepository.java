package ru.promoit.shortener.infra;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import ru.promoit.shortener.core.port.LinkRepository;
import ru.promoit.shortener.domain.ShortLink;

public final class InMemoryLinkRepository implements LinkRepository {

    private final Map<String, ShortLink> links = new ConcurrentHashMap<>();

    @Override
    public boolean saveIfAbsent(ShortLink link) {
        return links.putIfAbsent(link.getCode(), link) == null;
    }

    @Override
    public Optional<ShortLink> findByCode(String code) {
        return Optional.ofNullable(links.get(code));
    }

    @Override
    public List<ShortLink> findByOwner(UUID ownerId) {
        return links.values().stream().filter(link -> link.isOwnedBy(ownerId)).toList();
    }

    @Override
    public List<ShortLink> findAll() {
        return List.copyOf(links.values());
    }

    @Override
    public boolean delete(String code) {
        return links.remove(code) != null;
    }
}
