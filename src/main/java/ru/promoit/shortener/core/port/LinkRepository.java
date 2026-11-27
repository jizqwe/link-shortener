package ru.promoit.shortener.core.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ru.promoit.shortener.domain.ShortLink;

public interface LinkRepository {

    boolean saveIfAbsent(ShortLink link);

    Optional<ShortLink> findByCode(String code);

    List<ShortLink> findByOwner(UUID ownerId);

    List<ShortLink> findAll();

    boolean delete(String code);
}
