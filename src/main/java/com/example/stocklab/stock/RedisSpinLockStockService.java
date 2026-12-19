package com.example.stocklab.stock;

import com.example.stocklab.domain.Product;
import com.example.stocklab.domain.PurchaseOrder;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
public class RedisSpinLockStockService {

    static final long WAIT_MS = 10_000;   // 얼마나 기다릴지
    static final long LEASE_MS = 3_000;   // 얼마 뒤에 저절로 지워질지
    static final long RETRY_MS = 5;       // 못 잡으면 얼마 쉬고 다시 할지

    // 내 표지일 때만 지운다. GET과 DEL을 Redis 안에서 한 번에
    private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then "
                    + "  return redis.call('del', KEYS[1]) "
                    + "else "
                    + "  return 0 "
                    + "end", Long.class);

    private final StringRedisTemplate redisTemplate;
    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;
    private final TransactionTemplate transactionTemplate;

    public RedisSpinLockStockService(StringRedisTemplate redisTemplate, ProductRepository productRepository,
                                     PurchaseOrderRepository orderRepository, TransactionTemplate transactionTemplate) {
        this.redisTemplate = redisTemplate;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public void decrease(Long productId) {
        String key = "spinlock:product:" + productId;
        String token = UUID.randomUUID().toString();   // 내 표지

        // 1. 잡기 + 2. 못 잡으면 기다리기
        long deadline = System.currentTimeMillis() + WAIT_MS;

        while (true) {
            // SET key token NX PX 3000
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, token, Duration.ofMillis(LEASE_MS));
            if (Boolean.TRUE.equals(ok)) {
                break;
            }
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("락 대기 시간 초과");
            }
            sleep(RETRY_MS);
        }

        try {
            transactionTemplate.executeWithoutResult(status -> {
                Product product = productRepository.findById(productId).orElseThrow();
                product.decrease();
                orderRepository.save(new PurchaseOrder(productId));
            });                                                     // 커밋
        } finally {
            // 3. 풀기. 커밋 다음에, 내 표지일 때만
            redisTemplate.execute(UNLOCK, List.of(key), token);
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
