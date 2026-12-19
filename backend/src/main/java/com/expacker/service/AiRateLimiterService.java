package com.expacker.service;

import com.expacker.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AiRateLimiterService {

    private static final long WINDOW_MILLIS = 60_000L;

    @Value("${ai.rate-limit.max-requests-per-minute:20}")
    private int maxRequestsPerMinute;

    private final ConcurrentHashMap<Long, Deque<Long>> userRequestTimestamps = new ConcurrentHashMap<>();

    public void checkRateLimit(Long userId) {
        if (userId == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Deque<Long> timestamps = userRequestTimestamps.computeIfAbsent(userId, k -> new ArrayDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() >= WINDOW_MILLIS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequestsPerMinute) {
                throw new RateLimitExceededException(
                        "You are sending AI requests too quickly. Please wait a minute before trying again."
                );
            }
            timestamps.addLast(now);
        }
    }
}
