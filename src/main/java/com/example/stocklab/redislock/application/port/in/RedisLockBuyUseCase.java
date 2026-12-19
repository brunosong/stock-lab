package com.example.stocklab.redislock.application.port.in;

import com.example.stocklab.redislock.domain.LockOptions;

public interface RedisLockBuyUseCase {

    /** Redisson RLock 으로 줄을 세운 뒤, 락 없음 코드와 같은 "읽고 빼고 저장"을 합니다. */
    void withRedisson(long productId, LockOptions options);

    /** SET NX PX 로 직접 짠 락. 못 잡으면 조금 쉬었다가 다시 SET. */
    void withSpinLock(long productId, LockOptions options);
}
