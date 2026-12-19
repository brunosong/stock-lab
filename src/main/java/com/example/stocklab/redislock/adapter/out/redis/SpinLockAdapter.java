package com.example.stocklab.redislock.adapter.out.redis;

import com.example.stocklab.lab.Timeline;
import com.example.stocklab.redislock.application.port.out.LockPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Redis 명령으로 직접 짠 락.
 * <ul>
 *   <li>잡기: SET key 내표지 NX PX 쥐는시간</li>
 *   <li>기다리기: 못 잡으면 RETRY_MS 쉬고 다시 SET. 풀렸는지 알 길이 없어서 계속 두드립니다</li>
 *   <li>풀기: 내 표지일 때만 DEL. GET 과 DEL 사이에 남이 끼지 않게 Lua 로 한 번에</li>
 * </ul>
 */
@Component
public class SpinLockAdapter implements LockPort {

    static final long RETRY_MS = 5;

    private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then "
                    + "  return redis.call('del', KEYS[1]) "
                    + "else "
                    + "  return 0 "
                    + "end", Long.class);

    private final StringRedisTemplate redis;
    private final Timeline timeline;
    private final AtomicLong setCommands = new AtomicLong();

    public SpinLockAdapter(StringRedisTemplate redis, Timeline timeline) {
        this.redis = redis;
        this.timeline = timeline;
    }

    @Override
    public String kind() {
        return "spin";
    }

    @Override
    public boolean tryLock(String key, String token, long waitMs, long leaseMs) {
        long deadline = System.currentTimeMillis() + waitMs;
        int tries = 0;
        while (true) {
            tries++;
            setCommands.incrementAndGet();
            Boolean ok = redis.opsForValue().setIfAbsent(key, token, Duration.ofMillis(leaseMs));   // SET NX PX
            if (Boolean.TRUE.equals(ok)) {
                timeline.log("SET " + key + " " + shorten(token) + " NX PX " + leaseMs + " → 잡음 (" + tries + "번째 SET)");
                return true;
            }
            if (tries == 1) {
                timeline.log("SET NX → 남이 잡고 있음. " + RETRY_MS + "ms 마다 다시 SET");
            }
            if (System.currentTimeMillis() > deadline) {
                timeline.log(tries + "번 SET 했는데 못 잡음");
                return false;
            }
            sleep(RETRY_MS);
        }
    }

    @Override
    public void unlock(String key, String token, boolean safe) {
        if (safe) {
            Long deleted = redis.execute(UNLOCK, List.of(key), token);
            timeline.log("Lua: 내 표지(" + shorten(token) + ")일 때만 DEL → "
                    + (Long.valueOf(1).equals(deleted) ? "지움" : "내 것이 아니라 안 지움"));
        } else {
            String owner = redis.opsForValue().get(key);
            redis.delete(key);
            timeline.log("그냥 DEL " + key + (owner != null && !owner.equals(token)
                    ? " ← 남(" + shorten(owner) + ")의 락을 지움" : ""));
        }
    }

    /** 연습장 장치. SET 을 몇 번 보냈는지. */
    public long setCommands() {
        return setCommands.get();
    }

    public void resetCount() {
        setCommands.set(0);
    }

    private static String shorten(String token) {
        return token.substring(0, 8);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
