package com.replywise.ratelimit;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Simple fixed-window limiter: at most maxRequests per key (e.g. per IP) in each time window. */
public class RateLimiter {

    private record Window(long start, int count) {
    }

    private final int maxRequests;
    private final long windowMillis;
    private final LongSupplier clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(int maxRequests, long windowMillis, LongSupplier clock) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    /** Returns true if this request is allowed, false if the key is over its limit. */
    public boolean tryAcquire(String key) {
        long now = clock.getAsLong();
        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(e -> now - e.getValue().start() >= windowMillis); // stop memory growing forever
        }
        Window window = windows.compute(key, (k, old) ->
                (old == null || now - old.start() >= windowMillis)
                        ? new Window(now, 1)
                        : new Window(old.start(), old.count() + 1));
        return window.count() <= maxRequests;
    }
}
