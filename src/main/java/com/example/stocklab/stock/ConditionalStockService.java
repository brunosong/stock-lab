package com.example.stocklab.stock;

import com.example.stocklab.domain.PurchaseOrder;
import com.example.stocklab.domain.SoldOutException;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConditionalStockService {

    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;

    public ConditionalStockService(ProductRepository productRepository, PurchaseOrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public void decrease(Long productId) {
        int updated = productRepository.decreaseIfInStock(productId);
        if (updated == 0) {
            throw new SoldOutException(productId);
        }
        orderRepository.save(new PurchaseOrder(productId));
    }
}
