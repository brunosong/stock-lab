package com.example.stocklab.stock;

import com.example.stocklab.domain.PurchaseOrder;
import com.example.stocklab.domain.SoldOutException;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class RedisDecrStockService {

    private final StringRedisTemplate redisTemplate;
    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;
    private final TransactionTemplate transactionTemplate;

    public RedisDecrStockService(StringRedisTemplate redisTemplate, ProductRepository productRepository,
                                 PurchaseOrderRepository orderRepository, TransactionTemplate transactionTemplate) {
        this.redisTemplate = redisTemplate;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public static String stockKey(Long productId) {
        return "stock:product:" + productId;
    }

    public void decrease(Long productId) {
        Long left = redisTemplate.opsForValue().decrement(stockKey(productId));   // DECR
        if (left == null || left < 0) {
            throw new SoldOutException(productId);
        }

        try {
            transactionTemplate.executeWithoutResult(status -> {
                int updated = productRepository.decreaseIfInStock(productId);
                if (updated == 0) {
                    throw new IllegalStateException("Redis는 남았다는데 DB 재고가 없음");
                }
                orderRepository.save(new PurchaseOrder(productId));
            });
        } catch (RuntimeException e) {
            redisTemplate.opsForValue().increment(stockKey(productId)); // 되돌리기
            throw e;
        }

    }
}
