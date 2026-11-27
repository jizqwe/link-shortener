package ru.promoit.shortener.infra;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import ru.promoit.shortener.core.LinkService;

public final class ExpirationScheduler implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(ExpirationScheduler.class.getName());

    private final LinkService linkService;
    private final Duration interval;
    private final ScheduledExecutorService executor;

    public ExpirationScheduler(LinkService linkService, Duration interval) {
        this.linkService = Objects.requireNonNull(linkService, "linkService");
        this.interval = Objects.requireNonNull(interval, "interval");
        if (interval.isZero() || interval.isNegative()) {
            throw new IllegalArgumentException("interval must be positive");
        }
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "link-expiration");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void start() {
        long millis = interval.toMillis();
        executor.scheduleAtFixedRate(this::cleanup, millis, millis, TimeUnit.MILLISECONDS);
    }

    void cleanup() {
        try {
            int removed = linkService.removeExpired();
            if (removed > 0) {
                LOG.fine(() -> "Removed expired links: " + removed);
            }
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Failed to remove expired links", e);
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
