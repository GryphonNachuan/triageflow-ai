package com.triageflow.common;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dual-layer Caffeine rate limiter to protect SiliconFlow API costs:
 * 1) Per-IP hourly quota (default 5 real LLM calls / hour)
 * 2) Global daily quota (default 50 real LLM calls / day via TRIAGE_DAILY_QUOTA)
 */
@Component
public class RateLimitGuard {

    private final int maxPerIpPerHour;
    private final int maxGlobalPerDay;

    private final Cache<String, AtomicInteger> ipHourlyCache = Caffeine.newBuilder()
            .expireAfterWrite(1, TimeUnit.HOURS)
            .maximumSize(10_000)
            .build();

    private final Cache<LocalDate, AtomicInteger> dailyGlobalCache = Caffeine.newBuilder()
            .expireAfterWrite(2, TimeUnit.DAYS)
            .maximumSize(10)
            .build();

    public RateLimitGuard(
            @Value("${triageflow.rate-limit.ip-hourly-quota:5}") int maxPerIpPerHour,
            @Value("${triageflow.rate-limit.daily-quota:50}") int maxGlobalPerDay
    ) {
        this.maxPerIpPerHour = maxPerIpPerHour;
        this.maxGlobalPerDay = maxGlobalPerDay;
    }

    public record RateLimitDecision(
            boolean allowed,
            String reason,
            int ipRemaining,
            int dailyRemaining
    ) {}

    public synchronized RateLimitDecision tryAcquire(String clientIp) {
        String normalizedIp = (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.trim();
        AtomicInteger ipCounter = ipHourlyCache.get(normalizedIp, k -> new AtomicInteger(0));
        AtomicInteger dailyCounter = dailyGlobalCache.get(LocalDate.now(), k -> new AtomicInteger(0));

        if (dailyCounter.get() >= maxGlobalPerDay) {
            return new RateLimitDecision(
                    false,
                    "Daily global AI quota reached (" + maxGlobalPerDay + "/day). Showing fallback diagnosis.",
                    Math.max(0, maxPerIpPerHour - ipCounter.get()),
                    0
            );
        }
        if (ipCounter.get() >= maxPerIpPerHour) {
            return new RateLimitDecision(
                    false,
                    "Hourly rate limit reached for this IP (" + maxPerIpPerHour + "/hour). Showing fallback diagnosis.",
                    0,
                    Math.max(0, maxGlobalPerDay - dailyCounter.get())
            );
        }

        int newIp = ipCounter.incrementAndGet();
        int newDaily = dailyCounter.incrementAndGet();
        return new RateLimitDecision(
                true,
                "OK",
                Math.max(0, maxPerIpPerHour - newIp),
                Math.max(0, maxGlobalPerDay - newDaily)
        );
    }
}
