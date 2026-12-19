package com.example.stocklab;

import com.example.stocklab.domain.Product;
import com.example.stocklab.domain.SoldOutException;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import com.example.stocklab.stock.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

@SpringBootTest
public class StockConcurrencyTest {

    static final int STOCK = 100;
    static final int REQUESTS = 1_000;
    static final int THREADS = 10;

    @Autowired
    ProductRepository productRepository;
    @Autowired
    PurchaseOrderRepository orderRepository;

    @Autowired
    NoLockStockService noLock;

    @Autowired
    SyncTxStockService syncTx;

    @Autowired
    PessimisticStockService pessimistic;

    @Autowired
    StringRedisTemplate redisTemplate;

    @Test
    void noLock() throws Exception {
        run("no-lock", noLock::decrease);
    }

    @Test
    void syncTx() throws Exception {
        run("sync-tx", syncTx::decrease);
    }

    @Test
    void syncTx2() throws Exception {
        run("sync-tx", syncTx::decrease2);
    }

    @Test
    void pessimistic() throws Exception {
        run("pessimistic", pessimistic::decrease);
    }

    @Autowired
    ConditionalStockService conditional;

    @Test
    void conditional() throws Exception {
        run("conditional", conditional::decrease);
    }

    @Autowired
    OptimisticStockService optimistic;

    @Test
    void optimistic() throws Exception {
        run("optimistic", optimistic::decrease);
    }

    @Autowired RedissonStockService redisson;

    @Test
    void redisson() throws Exception {
        run("redisson", redisson::decrease);
    }

    @Autowired RedisSpinLockStockService spinLock;

    @Test
    void spinLock() throws Exception {
        run("spin-lock", spinLock::decrease);
    }

    @Autowired RedisDecrStockService redisDecr;

    @Test
    void redisDecr() throws Exception {
        run("redis-decr", redisDecr::decrease);
    }

    void run(String name, Consumer<Long> decrease) throws InterruptedException {
        // 매번 같은 출발선: 주문 비우고 재고 100짜리 상품 새로 만들기
        orderRepository.deleteAllInBatch();
        productRepository.deleteAllInBatch();
        Long productId = productRepository.save(new Product("limited", STOCK)).getId();

        redisTemplate.opsForValue().set(RedisDecrStockService.stockKey(productId), String.valueOf(STOCK));

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);         // 출발 신호
        CountDownLatch done = new CountDownLatch(REQUESTS);   // 다 끝났는지
        AtomicInteger success = new AtomicInteger();
        AtomicInteger soldOut = new AtomicInteger();
        Map<String, Integer> errors = new ConcurrentHashMap<>();

        for (int i = 0; i < REQUESTS; i++) {
            pool.submit(() -> {
                try {
                    start.await();                  // 다 같이 출발
                    decrease.accept(productId);
                    success.incrementAndGet();
                } catch (SoldOutException e) {
                    soldOut.incrementAndGet();
                } catch (Exception e) {
                    errors.merge(e.getClass().getSimpleName(), 1, Integer::sum);
                } finally {
                    done.countDown();
                }
            });
        }

        long begin = System.currentTimeMillis();
        start.countDown();
        done.await();
        long elapsed = System.currentTimeMillis() - begin;
        pool.shutdown();

        long orders = orderRepository.countByProductId(productId);
        int stockLeft = productRepository.findById(productId).orElseThrow().getStock();
        // | 방식 | 걸린 시간 | 성공 | 품절 | 그 밖의 실패 | 주문 행 수 | 남은 재고 |
        System.out.printf("| %s | %d | %d | %d | %s | %d | %d |%n",
                name, elapsed, success.get(), soldOut.get(), new TreeMap<>(errors), orders, stockLeft);
    }
}
