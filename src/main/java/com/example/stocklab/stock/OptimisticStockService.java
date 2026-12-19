package com.example.stocklab.stock;

import com.example.stocklab.domain.Product;
import com.example.stocklab.domain.PurchaseOrder;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OptimisticStockService {

    static final int MAX_ATTEMPTS = 10;

    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;
    private final TransactionTemplate transactionTemplate;

    public OptimisticStockService(ProductRepository productRepository, PurchaseOrderRepository orderRepository,
                                  TransactionTemplate transactionTemplate) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public void decrease(Long productId) {
        for (int attempt = 1;;attempt++) {
            try {
                transactionTemplate.executeWithoutResult(status -> {
                    Product product = productRepository.findById(productId).orElseThrow();
                    product.decrease();
                    orderRepository.save(new PurchaseOrder(productId));
                });
                return;
            } catch (OptimisticLockingFailureException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw e;
                }
                sleep(10);
            }
        }
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
