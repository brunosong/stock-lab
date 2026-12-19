package com.example.stocklab.stock;

import com.example.stocklab.domain.Product;
import com.example.stocklab.domain.PurchaseOrder;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.TimeUnit;

@Service
public class RedissonStockService {

    static final long WAIT_MS = 10_000;   // 락을 얼마나 기다릴지
    static final long LEASE_MS = 3_000;   // 잡은 락을 얼마나 쥐고 있을지. 지나면 Redis가 알아서 지움

    private final RedissonClient redissonClient;
    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;
    private final TransactionTemplate transactionTemplate;

    public RedissonStockService(RedissonClient redissonClient, ProductRepository productRepository,
                                PurchaseOrderRepository orderRepository, TransactionTemplate transactionTemplate) {
        this.redissonClient = redissonClient;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public void decrease(Long productId) {
        RLock lock = redissonClient.getLock("lock:product:" + productId);
        boolean locked;

        try {
            locked = lock.tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException();
        }

        if (!locked) {
            throw new IllegalStateException("락 대기 시간 초과");
        }

        try {
            transactionTemplate.executeWithoutResult(status -> {
                Product product = productRepository.findById(productId).orElseThrow();
                product.decrease();
                orderRepository.save(new PurchaseOrder(productId));
            });
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

}
