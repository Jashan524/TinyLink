
package com.example.tinylink.service;

import com.example.tinylink.model.RateLimitData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class RateLimitService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${tinylink.rate-limit.requests-per-minute}")
    private int requestsPerMinute;

    @Value("${tinylink.rate-limit.requests-per-hour}")
    private int requestsPerHour;

    private static final String REDIS_KEY_PREFIX = "ratelimit:";

    public boolean isAllowed(String clientIp) {

        String redisKey = REDIS_KEY_PREFIX + clientIp;
        LocalDateTime now = LocalDateTime.now();

        RateLimitData data = getRateLimitDataFromRedis(redisKey);

        if (data == null) {
            data = RateLimitData.builder()
                    .minuteCount(0)
                    .hourCount(0)
                    .minuteWindowStart(now)
                    .hourWindowStart(now)
                    .build();
        }

        if (!isWithinMinuteWindow(data, now)) {
            data.setMinuteCount(0);
            data.setMinuteWindowStart(now);
        }

        if (!isWithinHourWindow(data, now)) {
            data.setHourCount(0);
            data.setHourWindowStart(now);
        }

        if (data.getMinuteCount() >= requestsPerMinute) {
            log.warn("Minute limit exceeded for {}", clientIp);
            return false;
        }

        if (data.getHourCount() >= requestsPerHour) {
            log.warn("Hour limit exceeded for {}", clientIp);
            return false;
        }

        data.setMinuteCount(data.getMinuteCount() + 1);
        data.setHourCount(data.getHourCount() + 1);

        saveRateLimitDataToRedis(redisKey, data);

        return true;
    }

    private boolean isWithinHourWindow(
            RateLimitData data,
            LocalDateTime now
    ) {
        return data.getHourWindowStart() != null
                && ChronoUnit.HOURS.between(
                data.getHourWindowStart(), now
        ) < 1;
    }

    private boolean isWithinMinuteWindow(
            RateLimitData data,
            LocalDateTime now
    ) {
        return data.getMinuteWindowStart() != null
                && ChronoUnit.MINUTES.between(
                data.getMinuteWindowStart(), now
        ) < 1;
    }

    private void saveRateLimitDataToRedis(
            String redisKey,
            RateLimitData data
    ) {
        try {
            redisTemplate.opsForValue().set(
                    redisKey,
                    data,
                    1,
                    TimeUnit.HOURS
            );
        } catch (Exception e) {
            log.error(
                    "Failed to save rate limit data to Redis",
                    e
            );

            throw new IllegalStateException(
                    "Rate limiting service is unavailable"
            );
        }
    }

    private RateLimitData getRateLimitDataFromRedis(String redisKey) {
        try {
            Object redisData = redisTemplate.opsForValue().get(redisKey);

            if (redisData == null) {
                return null;
            }

            return objectMapper.convertValue(
                    redisData,
                    RateLimitData.class
            );

        } catch (Exception e) {
            log.error(
                    "Failed to get rate limit data from Redis",
                    e
            );

            throw new IllegalStateException(
                    "Rate limiting service is unavailable"
            );
        }
    }

    public int getRemainingRequests(String clientIp) {

        String redisKey = REDIS_KEY_PREFIX + clientIp;
        RateLimitData data = getRateLimitDataFromRedis(redisKey);

        if (data == null) {
            return requestsPerMinute;
        }

        LocalDateTime now = LocalDateTime.now();

        if (!isWithinMinuteWindow(data, now)) {
            return requestsPerMinute;
        }

        return Math.max(
                0,
                requestsPerMinute - data.getMinuteCount()
        );
    }

    public long getTimeUntilReset(String clientIp) {

        String redisKey = REDIS_KEY_PREFIX + clientIp;
        RateLimitData data = getRateLimitDataFromRedis(redisKey);

        if (data == null) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();

        if (data.getMinuteCount() >= requestsPerMinute) {
            LocalDateTime nextMinute =
                    data.getMinuteWindowStart().plusMinutes(1);

            return Math.max(
                    0,
                    ChronoUnit.SECONDS.between(now, nextMinute)
            );
        }

        if (data.getHourCount() >= requestsPerHour) {
            LocalDateTime nextHour =
                    data.getHourWindowStart().plusHours(1);

            return Math.max(
                    0,
                    ChronoUnit.SECONDS.between(now, nextHour)
            );
        }

        return 0;
    }
}
