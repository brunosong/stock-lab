package com.example.stocklab.decr.application;

import com.example.stocklab.decr.application.port.in.DecrBuyUseCase;
import com.example.stocklab.decr.application.port.out.StockCounterPort;
import com.example.stocklab.decr.application.port.out.StockDbPort;
import com.example.stocklab.decr.domain.DecrOptions;
import com.example.stocklab.decr.domain.ServerCrashedException;
import com.example.stocklab.decr.domain.SoldOutException;
import com.example.stocklab.lab.Timeline;
import com.example.stocklab.lab.TxTrace;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Redis 에서 100명만 통과시키고 나머지는 DB 에 오기 전에 돌려보냅니다. DB 가 받는 요청이 1,000건에서 100건으로 줄어듭니다.
 * 대신 숫자가 Redis 와 DB 두 군데에 있어서 어긋날 수 있습니다.
 */
@Service
public class DecrBuyService implements DecrBuyUseCase {

    private final StockCounterPort counter;
    private final StockDbPort db;
    private final TransactionTemplate transaction;
    private final Timeline timeline;
    private final TxTrace tx;

    /** 연습장 장치. DB 쓰기 시도 횟수. 몇 번에 한 번 실패시킬지 셉니다. */
    private final AtomicInteger dbWrites = new AtomicInteger();

    public DecrBuyService(StockCounterPort counter, StockDbPort db, TransactionTemplate transaction,
                          Timeline timeline, TxTrace tx) {
        this.counter = counter;
        this.db = db;
        this.transaction = transaction;
        this.timeline = timeline;
        this.tx = tx;
    }

    @Override
    public void buy(long productId, DecrOptions options) {
        long left = counter.decrement(productId);
        if (left < 0) {
            throw new SoldOutException(productId);
        }
        if (options.crashEvery() > 0 && (left + 1) % options.crashEvery() == 0) {
            timeline.log("서버가 죽음. Redis 는 줄었는데 DB 에는 아무것도 안 감");
            throw new ServerCrashedException();
        }
        try {
            transaction.executeWithoutResult(status -> {
                tx.trace();
                int write = dbWrites.incrementAndGet();
                if (options.failEvery() > 0 && write % options.failEvery() == 0) {
                    timeline.log("DB 쓰기 실패 흉내");
                    throw new IllegalStateException("DB 쓰기 실패 흉내");
                }
                if (db.decreaseIfInStock(productId) == 0) {
                    throw new IllegalStateException("Redis 는 남았다는데 DB 재고가 없음");
                }
                db.insertOrder(productId);
            });
        } catch (RuntimeException e) {
            if (options.compensate()) {
                counter.increment(productId);   // 되돌리기
            }
            throw e;
        }
    }

    @Override
    public void refill(long productId) {
        int stock = db.stock(productId);
        counter.set(productId, stock);
        timeline.log("Redis 숫자를 DB 재고 " + stock + " 로 다시 채움");
    }

    public int dbWrites() {
        return dbWrites.get();
    }

    public void resetCounts() {
        dbWrites.set(0);
    }
}
