package com.example.stocklab.stock;

import com.example.stocklab.domain.Product;
import com.example.stocklab.domain.PurchaseOrder;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PessimisticStockService {

    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;

    public PessimisticStockService(ProductRepository productRepository, PurchaseOrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public void decrease(Long productId) {
        Product product = productRepository.findByIdForUpdate(productId).orElseThrow();
        product.decrease();
        orderRepository.save(new PurchaseOrder(productId));
    }
}
