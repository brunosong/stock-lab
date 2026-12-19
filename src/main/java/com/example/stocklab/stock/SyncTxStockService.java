package com.example.stocklab.stock;

import com.example.stocklab.domain.Product;
import com.example.stocklab.domain.PurchaseOrder;
import com.example.stocklab.repository.ProductRepository;
import com.example.stocklab.repository.PurchaseOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SyncTxStockService {

    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;

    public SyncTxStockService(ProductRepository productRepository, PurchaseOrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    public synchronized void decrease(Long productId) {
        Product product = productRepository.findById(productId).orElseThrow();
        product.decrease();
        productRepository.save(product);   // 트랜잭션이 없으니 직접 저장
        orderRepository.save(new PurchaseOrder(productId));
    }

    // 한건씩 들어와서 처리가 되지만 @Transactional이 붙어서 Synchronized 밖에서 커밋을 하기 때문에 한꺼번에 숫자가 변하게 된다.
    @Transactional
    public synchronized void decrease2(Long productId) {
        Product product = productRepository.findById(productId).orElseThrow();
        product.decrease();
        orderRepository.save(new PurchaseOrder(productId));
    }

}
