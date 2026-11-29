package com.lostandfound.tasks;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One shared pool of worker threads for all background work (database calls,
 * matching, statistics, JSON import/export).
 *
 * Using a pool instead of "new Thread()" every time keeps the number of threads
 * under control. The threads are daemon threads so they never stop the app from closing.
 */
public final class BackgroundExecutor {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, named("worker"));

    private BackgroundExecutor() {}

    public static void execute(Runnable task)
    {
        POOL.execute(task);
    }

    /** Called from Main.stop() when the window closes. */
    public static void shutdown()
    {
        POOL.shutdownNow();
    }

    /** Creates daemon threads called worker-1, worker-2, ... (easier to read in the debugger). */
    static ThreadFactory named(String prefix)
    {
        AtomicInteger counter = new AtomicInteger();
        return runnable -> {
            Thread t = new Thread(runnable, prefix + "-" + counter.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
    }
}
