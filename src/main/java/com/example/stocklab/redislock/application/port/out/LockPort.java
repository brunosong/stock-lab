package com.example.stocklab.redislock.application.port.out;

/**
 * 서버 여러 대가 같이 보는 락. Redisson 으로 잡는지 Redis 명령으로 직접 잡는지는 어댑터가 정합니다.
 */
public interface LockPort {

    /** "redisson" 또는 "spin". 서비스가 어댑터를 고를 때 씁니다. */
    String kind();

    /** waitMs 안에 잡으면 true. 잡은 락은 leaseMs 뒤에 저절로 사라집니다. token 은 "내 락" 표지. */
    boolean tryLock(String key, String token, long waitMs, long leaseMs);

    /** safe 면 내 락일 때만 풉니다. 아니면 그냥 풉니다. */
    void unlock(String key, String token, boolean safe);
}
