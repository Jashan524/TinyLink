package com.example.tinylink.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;

    @Value("${tinylink.rate-limit.requests-per-minute}")
    private int requestsPerMinute;

    @Value("${tinylink.rate-limit.requests-per-hour}")
    private int requestsPerHour;

    private static final String REDIS_KEY_PREFIX = "ratelimit:";
    private static final String MINUTE_SUFFIX = ":minute";
    private static final String HOUR_SUFFIX = ":hour";

    /*
     * Check and increment both fixed-window counters in one Redis operation.
     * The first request starts each window; rejected requests do not consume
     * additional quota, matching the existing service's behavior.
     */
    private static final DefaultRedisScript<List> CHECK_AND_INCREMENT_SCRIPT =
            new DefaultRedisScript<>("""
                    local minuteCount = tonumber(redis.call('GET', KEYS[1]) or '0')
                    local hourCount = tonumber(redis.call('GET', KEYS[2]) or '0')

                    if minuteCount >= tonumber(ARGV[1]) or hourCount >= tonumber(ARGV[2]) then
                        return {0, minuteCount, hourCount}
                    end

                    minuteCount = redis.call('INCR', KEYS[1])
                    if minuteCount == 1 then redis.call('EXPIRE', KEYS[1], 60) end

                    hourCount = redis.call('INCR', KEYS[2])
                    if hourCount == 1 then redis.call('EXPIRE', KEYS[2], 3600) end

                    return {1, minuteCount, hourCount}
                    """, List.class);

    public boolean isAllowed(String clientIp) {
        String baseKey = REDIS_KEY_PREFIX + clientIp;
        try {
            List<?> result = redisTemplate.execute(
                    CHECK_AND_INCREMENT_SCRIPT,
                    List.of(baseKey + MINUTE_SUFFIX, baseKey + HOUR_SUFFIX),
                    String.valueOf(requestsPerMinute),
                    String.valueOf(requestsPerHour)
            );

            if (result == null || result.isEmpty()) {
                throw new IllegalStateException("Redis returned an empty rate-limit result");
            }

            boolean allowed = Long.parseLong(result.get(0).toString()) == 1L;
            if (!allowed) {
                log.warn("Rate limit exceeded for {}", clientIp);
            }
            return allowed;
        } catch (Exception e) {
            log.error("Failed to execute atomic rate limit operation", e);
            throw new IllegalStateException("Rate limiting service is unavailable", e);
        }
    }

    public int getRemainingRequests(String clientIp) {
        String key = REDIS_KEY_PREFIX + clientIp + MINUTE_SUFFIX;
        try {
            String count = redisTemplate.opsForValue().get(key);
            if (count == null) return requestsPerMinute;
            return Math.max(0, requestsPerMinute - Integer.parseInt(count));
        } catch (Exception e) {
            log.error("Failed to read remaining rate-limit quota", e);
            throw new IllegalStateException("Rate limiting service is unavailable", e);
        }
    }

    public long getTimeUntilReset(String clientIp) {
        String baseKey = REDIS_KEY_PREFIX + clientIp;
        try {
            String minuteCount = redisTemplate.opsForValue().get(baseKey + MINUTE_SUFFIX);
            if (minuteCount != null && Integer.parseInt(minuteCount) >= requestsPerMinute) {
                Long ttl = redisTemplate.getExpire(baseKey + MINUTE_SUFFIX, TimeUnit.SECONDS);
                return ttl == null ? 0 : Math.max(0, ttl);
            }

            String hourCount = redisTemplate.opsForValue().get(baseKey + HOUR_SUFFIX);
            if (hourCount != null && Integer.parseInt(hourCount) >= requestsPerHour) {
                Long ttl = redisTemplate.getExpire(baseKey + HOUR_SUFFIX, TimeUnit.SECONDS);
                return ttl == null ? 0 : Math.max(0, ttl);
            }
            return 0;
        } catch (Exception e) {
            log.error("Failed to read rate-limit reset time", e);
            throw new IllegalStateException("Rate limiting service is unavailable", e);
        }
    }
}
