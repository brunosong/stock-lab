package com.example.stocklab.redislock.application;

import com.example.stocklab.lab.Timeline;
import com.example.stocklab.lab.TxTrace;
import com.example.stocklab.redislock.application.port.in.RedisLockBuyUseCase;
import com.example.stocklab.redislock.application.port.out.LockPort;
import com.example.stocklab.redislock.application.port.out.StockDbPort;
import com.example.stocklab.redislock.domain.LockOptions;
import com.example.stocklab.redislock.domain.LockTimeoutException;
import com.example.stocklab.redislock.domain.Product;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 분산 락 순서: 락 잡기 → 트랜잭션 → 커밋 → 락 풀기. 락이 트랜잭션 바깥에 있어야, 락을 풀 때 이미 커밋돼 있습니다
 * (synchronized + @Transactional 에서 틀린 이유를 뒤집은 모양).
 *
 * <p>DB 코드는 락 없음과 똑같이 "읽고 빼고 저장"입니다. 그래서 락이 작업 도중에 풀리면 바로 갱신 손실이 납니다.
 */
@Service
public class RedisLockBuyService implements RedisLockBuyUseCase {

    private final Map<String, LockPort> locks;
    private final StockDbPort db;
    private final TransactionTemplate transaction;
    private final Timeline timeline;
    private final TxTrace tx;

    /** 연습장 장치. 지금 락 안에 누가 있는지. 둘 이상이면 락이 제 할 일을 못 한 것입니다. */
    private final Set<String> inside = ConcurrentHashMap.newKeySet();
    private final AtomicInteger overlaps = new AtomicInteger();

    public RedisLockBuyService(List<LockPort> locks, StockDbPort db, TransactionTemplate transaction,
                               Timeline timeline, TxTrace tx) {
        this.locks = locks.stream().collect(Collectors.toMap(LockPort::kind, Function.identity()));
        this.db = db;
        this.transaction = transaction;
        this.timeline = timeline;
        this.tx = tx;
    }

    public static String redissonKey(long productId) {
        return "lock:product:" + productId;
    }

    public static String spinKey(long productId) {
        return "spinlock:product:" + productId;
    }

    @Override
    public void withRedisson(long productId, LockOptions options) {
        buy(locks.get("redisson"), redissonKey(productId), productId, options);
    }

    @Override
    public void withSpinLock(long productId, LockOptions options) {
        buy(locks.get("spin"), spinKey(productId), productId, options);
    }

    private void buy(LockPort lock, String key, long productId, LockOptions options) {
        String token = UUID.randomUUID().toString();
        if (!lock.tryLock(key, token, options.waitMs(), options.leaseMs())) {
            throw new LockTimeoutException(key, options.waitMs());
        }
        enter();
        try {
            transaction.executeWithoutResult(status -> {
                tx.trace();
                Product product = db.find(productId);
                work(options.workMs());
                db.updateStock(product.decreased());
                db.insertOrder(productId);
            });
        } finally {
            leave();
            lock.unlock(key, token, options.safeUnlock());
        }
    }

    private void enter() {
        String me = Thread.currentThread().getName();
        if (!inside.isEmpty()) {
            overlaps.incrementAndGet();
            timeline.log("락 안에 들어옴. 그런데 " + inside + " 가 아직 안에 있음 ← 동시에 들어옴");
        } else {
            timeline.log("락 안에 들어옴 (혼자)");
        }
        inside.add(me);
    }

    private void leave() {
        inside.remove(Thread.currentThread().getName());
    }

    private void work(long ms) {
        if (ms <= 0) {
            return;
        }
        timeline.log("느린 작업 " + ms + "ms");
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 연습장 장치. 락 안에 둘 이상 있었던 횟수. */
    public int overlaps() {
        return overlaps.get();
    }

    public void resetOverlaps() {
        overlaps.set(0);
        inside.clear();
    }
}
