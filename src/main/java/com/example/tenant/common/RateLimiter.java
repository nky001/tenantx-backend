package com.example.tenant.common;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public class RateLimiter {
    private final ConcurrentHashMap<String, Queue<Long>> requestTimestamps = new ConcurrentHashMap<>();
    private final int maxRequests;
    private final long windowMillis;

    public RateLimiter(int maxRequests, long windowMillis) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
    }

    public boolean allow(String key) {
        long currentTime = System.currentTimeMillis();
        Queue<Long> timestamps = requestTimestamps.computeIfAbsent(key, k -> new ConcurrentLinkedQueue<>());
        
        while (!timestamps.isEmpty() && currentTime - timestamps.peek() > windowMillis) {
            timestamps.poll();
        }
        
        if (timestamps.size() >= maxRequests) {
            return false;
        }
        
        timestamps.offer(currentTime);
        return true;
    }
}