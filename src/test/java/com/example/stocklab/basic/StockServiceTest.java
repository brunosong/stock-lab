package com.example.stocklab.basic;

import com.example.stocklab.basic.application.StockService;
import com.example.stocklab.basic.domain.Product;
import com.example.stocklab.basic.domain.SoldOutException;
import com.example.stocklab.basic.repository.ProductRepository;
import com.example.stocklab.basic.repository.PurchaseOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실무 모양(JPA) 세 가지가 재고 100 에 요청 1,000건을 받아 정확히 100개만 파는지 봅니다.
 * 위에서 아래로: 상품 만들기 → 다 같이 출발 → 성공, 품절, 실패 세기 → 주문 행 수와 남은 재고 확인.
 * MySQL 만 떠 있으면 됩니다(연습장의 Redis 빈 때문에 Redis 도 띄워 둡니다).
 */
@SpringBootTest(properties = "server.port=0")
class StockServiceTest {

    static final int STOCK = 100;
    static final int REQUESTS = 1_000;
    static final int THREADS = 10;

    @Autowired
    StockService stockService;
    @Autowired
    ProductRepository productRepository;
    @Autowired
    PurchaseOrderRepository orderRepository;

    @Test
    void conditional() throws Exception {
        run("조건부 UPDATE", stockService::decreaseConditional);
    }

    @Test
    void pessimistic() throws Exception {
        run("비관적 락", stockService::decreasePessimistic);
    }

    @Test
    void optimistic() throws Exception {
        run("낙관적 락", stockService::decreaseOptimistic);
    }

    void run(String name, BiConsumer<Long, String> decrease) throws InterruptedException {
        Long productId = productRepository.save(new Product("basic " + name, STOCK)).getId();

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(REQUESTS);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger soldOut = new AtomicInteger();
        Map<String, Integer> errors = new ConcurrentHashMap<>();

        for (int i = 0; i < REQUESTS; i++) {
            String buyer = "basic-" + i;
            pool.submit(() -> {
                try {
                    start.await();
                    decrease.accept(productId, buyer);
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
        System.out.printf("| %s | %d | %d | %d | %s | %d | %d |%n",
                name, elapsed, success.get(), soldOut.get(), new TreeMap<>(errors), orders, stockLeft);

        assertThat(orders).isEqualTo(STOCK);
        assertThat(stockLeft).isZero();
        assertThat(success.get()).isEqualTo(STOCK);
    }
}
