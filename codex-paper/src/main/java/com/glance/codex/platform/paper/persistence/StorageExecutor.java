package com.glance.codex.platform.paper.persistence;

import com.google.inject.Singleton;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Threads of Codex's own for storage reads and writes, kept off the shared common pool.
 * Another plugin can hold that pool for minutes after a boot, and every journal open would wait behind it.
 */
@Singleton
public final class StorageExecutor implements Executor, AutoCloseable {

    private static final int THREADS = 4;

    private final AtomicInteger counter = new AtomicInteger();
    private final ExecutorService pool = Executors.newFixedThreadPool(THREADS, task -> {
        Thread thread = new Thread(task, "Codex Storage #" + counter.incrementAndGet());
        thread.setDaemon(true);
        return thread;
    });

    @Override
    public void execute(@NotNull Runnable command) {
        pool.execute(command);
    }

    /** Lets queued writes finish before the connections behind them close. */
    @Override
    public void close() {
        pool.shutdown();
        try {
            if (!pool.awaitTermination(10, TimeUnit.SECONDS)) pool.shutdownNow();
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
