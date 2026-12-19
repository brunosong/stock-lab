package com.example.stocklab.redislock.domain;

/**
 * 락을 어떻게 쓸지.
 *
 * @param waitMs     락을 얼마나 기다릴지
 * @param leaseMs    잡은 락을 얼마나 쥐고 있을지. 지나면 Redis 가 키를 지움
 * @param workMs     락 안에서 일부러 더 걸리게 할 시간(외부 호출 같은 느린 일 흉내). 0 이면 없음
 * @param safeUnlock true 면 내 락일 때만 풂(Redisson isHeldByCurrentThread, 직접 짠 것은 Lua). false 면 그냥 풂
 */
public record LockOptions(long waitMs, long leaseMs, long workMs, boolean safeUnlock) {

    public static final LockOptions DEFAULT = new LockOptions(10_000, 3_000, 0, true);

    public LockOptions withWork(long ms) {
        return new LockOptions(waitMs, leaseMs, ms, safeUnlock);
    }

    @Override
    public String toString() {
        return "대기 " + waitMs + "ms, 쥐는 시간 " + leaseMs + "ms, 작업 " + workMs + "ms, "
                + (safeUnlock ? "내 것만 풀기" : "그냥 풀기");
    }
}
