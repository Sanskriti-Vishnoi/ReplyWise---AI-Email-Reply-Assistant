package com.replywise.ratelimit;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final RateLimiter limiter = new RateLimiter(3, 60_000, now::get);

    @Test
    void allowsRequestsUpToTheLimitThenBlocks() {
        assertTrue(limiter.tryAcquire("1.1.1.1"));
        assertTrue(limiter.tryAcquire("1.1.1.1"));
        assertTrue(limiter.tryAcquire("1.1.1.1"));
        assertFalse(limiter.tryAcquire("1.1.1.1"));
        assertFalse(limiter.tryAcquire("1.1.1.1"));
    }

    @Test
    void eachClientHasItsOwnLimit() {
        for (int i = 0; i < 3; i++) limiter.tryAcquire("1.1.1.1");

        assertFalse(limiter.tryAcquire("1.1.1.1"));
        assertTrue(limiter.tryAcquire("2.2.2.2"));
    }

    @Test
    void limitResetsAfterTheWindowPasses() {
        for (int i = 0; i < 3; i++) limiter.tryAcquire("1.1.1.1");
        assertFalse(limiter.tryAcquire("1.1.1.1"));

        now.addAndGet(60_000);

        assertTrue(limiter.tryAcquire("1.1.1.1"));
    }

    @Test
    void stillBlockedJustBeforeTheWindowEnds() {
        for (int i = 0; i < 3; i++) limiter.tryAcquire("1.1.1.1");

        now.addAndGet(59_999);

        assertFalse(limiter.tryAcquire("1.1.1.1"));
    }
}
