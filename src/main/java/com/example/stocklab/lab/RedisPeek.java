package com.example.stocklab.lab;

import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 결과 확인과 화면 상태 표시용으로 Redis 키를 들여다봅니다. 락을 잡고 숫자를 빼는 코드는 각 기능의
 * Redis 어댑터(adapter/out/redis)에 있고, 이건 연습장 장치입니다.
 */
@Component
public class RedisPeek {

    private final StringRedisTemplate redis;

    public RedisPeek(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean exists(String key) {
        return Boolean.TRUE.equals(redis.hasKey(key));
    }

    /** 상태 표 한 칸. 값과 남은 시간. Redisson 락은 해시라서 해시도 읽습니다. */
    public String describe(String key) {
        DataType type = redis.type(key);
        if (type == null || type == DataType.NONE) {
            return "(없음)";
        }
        String value = type == DataType.HASH
                ? "해시 " + redis.opsForHash().entries(key)
                : redis.opsForValue().get(key);
        Long ttl = redis.getExpire(key, java.util.concurrent.TimeUnit.MILLISECONDS);
        return value + (ttl != null && ttl >= 0 ? "  남은 시간 " + ttl + "ms" : "");
    }

    public void clear(String... patterns) {
        for (String pattern : patterns) {
            Set<String> keys = redis.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        }
    }
}
