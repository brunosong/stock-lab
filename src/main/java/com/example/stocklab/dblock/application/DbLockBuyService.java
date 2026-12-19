package com.example.stocklab.dblock.application;

import com.example.stocklab.dblock.application.port.in.DbLockBuyUseCase;
import com.example.stocklab.dblock.application.port.out.StockDbPort;
import com.example.stocklab.dblock.domain.Product;
import com.example.stocklab.dblock.domain.SoldOutException;
import com.example.stocklab.lab.Gate;
import com.example.stocklab.lab.Timeline;
import com.example.stocklab.lab.TxTrace;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 세 방법 모두 DB 가 줄을 세우니 서버가 몇 대여도 맞습니다. 차이는 기다리는 곳과 실패하는 모양입니다.
 */
@Service
public class DbLockBuyService implements DbLockBuyUseCase {

    public static final String AFTER_READ = "재고 읽은 뒤";
    public static final String AFTER_UPDATE = "UPDATE 뒤";

    private final StockDbPort db;
    private final TransactionTemplate transaction;
    private final Gate gate;
    private final Timeline timeline;
    private final TxTrace tx;

    public DbLockBuyService(StockDbPort db, TransactionTemplate transaction, Gate gate, Timeline timeline, TxTrace tx) {
        this.db = db;
        this.transaction = transaction;
        this.gate = gate;
        this.timeline = timeline;
        this.tx = tx;
    }

    @Override
    @Transactional
    public void pessimistic(long productId) {
        tx.trace();
        Product product = db.findForUpdate(productId);   // 남이 잡고 있으면 여기서 기다림
        gate.pass(AFTER_READ);
        db.updateStock(product.decreased());
        db.insertOrder(productId);
    }

    @Override
    @Transactional
    public void conditional(long productId) {
        tx.trace();
        int updated = db.decreaseIfInStock(productId);    // 남이 같은 행을 고치는 중이면 여기서 기다림
        if (updated == 0) {
            throw new SoldOutException(productId);
        }
        gate.pass(AFTER_UPDATE);
        db.insertOrder(productId);
    }

    /**
     * 시도마다 트랜잭션을 새로 엽니다. 충돌한 트랜잭션은 롤백하고, 새 트랜잭션에서 최신 값을 다시 읽어야 하니까요.
     * 그래서 @Transactional 대신 TransactionTemplate 을 반복문 안에 둡니다.
     */
    @Override
    public void optimistic(long productId, int maxAttempts) {
        for (int attempt = 1; ; attempt++) {
            int current = attempt;
            try {
                transaction.executeWithoutResult(status -> {
                    tx.trace();
                    if (current > 1) {
                        timeline.log(current + "번째 시도");
                    }
                    Product product = db.find(productId);
                    gate.pass(AFTER_READ);
                    if (db.updateStockIfVersion(product.decreased()) == 0) {
                        throw new OptimisticLockingFailureException(
                                "버전 " + product.version() + " 으로 읽었는데 그사이 누가 먼저 고쳤습니다");
                    }
                    db.insertOrder(productId);
                });
                return;
            } catch (OptimisticLockingFailureException e) {
                if (attempt >= maxAttempts) {
                    timeline.log(maxAttempts + "번 다 충돌해서 포기");
                    throw e;
                }
                sleep(10);
            }
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
