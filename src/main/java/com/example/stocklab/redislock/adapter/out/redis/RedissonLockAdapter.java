package com.example.stocklab.redislock.adapter.out.redis;

import com.example.stocklab.lab.Timeline;
import com.example.stocklab.redislock.application.port.out.LockPort;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Redisson RLock. 잡기는 Lua 스크립트, 기다리기는 pub/sub 알림(풀렸다는 메시지가 오면 다시 시도)입니다.
 * 락은 스레드 것이라 token 을 쓰지 않습니다. 같은 스레드에서 잡고 풀어야 합니다.
 */
@Component
public class RedissonLockAdapter implements LockPort {

    private final RedissonClient redisson;
    private final Timeline timeline;

    public RedissonLockAdapter(RedissonClient redisson, Timeline timeline) {
        this.redisson = redisson;
        this.timeline = timeline;
    }

    @Override
    public String kind() {
        return "redisson";
    }

    @Override
    public boolean tryLock(String key, String token, long waitMs, long leaseMs) {
        timeline.log("tryLock(" + key + ", 대기 " + waitMs + "ms, 쥐는 시간 " + leaseMs + "ms)");
        try {
            boolean locked = redisson.getLock(key).tryLock(waitMs, leaseMs, TimeUnit.MILLISECONDS);
            timeline.log(locked ? "락 잡음" : "대기 시간 안에 못 잡음");
            return locked;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * 쥐는 시간이 지나 락이 이미 사라졌거나 남이 다시 잡았으면, unlock() 은 IllegalMonitorStateException 을 냅니다.
     * 이 예외가 finally 에서 나면 원래 결과(성공, 품절)를 덮어씁니다. 그래서 isHeldByCurrentThread() 를 먼저 봅니다.
     */
    @Override
    public void unlock(String key, String token, boolean safe) {
        RLock lock = redisson.getLock(key);
        if (safe && !lock.isHeldByCurrentThread()) {
            timeline.log("내 락이 아님(쥐는 시간이 지나 이미 사라짐). 안 풂");
            return;
        }
        lock.unlock();
        timeline.log("unlock");
    }
}
