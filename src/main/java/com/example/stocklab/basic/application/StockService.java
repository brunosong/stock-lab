package com.example.stocklab.basic.application;

import com.example.stocklab.basic.domain.Product;
import com.example.stocklab.basic.domain.PurchaseOrder;
import com.example.stocklab.basic.domain.SoldOutException;
import com.example.stocklab.basic.repository.ProductRepository;
import com.example.stocklab.basic.repository.PurchaseOrderRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실무에서 JPA 로 짜는 모양 그대로의 재고 차감. 연습장 장치(멈춤 지점, 타임라인)가 없습니다.
 *
 * <p>고르는 기준:
 * <ul>
 *   <li>확인과 차감을 쿼리 한 줄로 쓸 수 있으면 {@link #decreaseConditional}. 가장 가볍습니다.</li>
 *   <li>읽은 값을 보고 앱에서 판단해야 하면 {@link #decreasePessimistic}.</li>
 *   <li>충돌이 드문 데이터(선착순이 아닌 일반 수정)면 {@link #decreaseOptimistic}.</li>
 * </ul>
 */
@Service
public class StockService {

    static final int MAX_ATTEMPTS = 100;

    private final ProductRepository productRepository;
    private final PurchaseOrderRepository orderRepository;
    private final TransactionTemplate transactionTemplate;

    public StockService(ProductRepository productRepository, PurchaseOrderRepository orderRepository,
                        TransactionTemplate transactionTemplate) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional
    public void decreaseConditional(Long productId, String buyer) {
        if (productRepository.decreaseIfInStock(productId) == 0) {
            throw new SoldOutException(productId);
        }
        orderRepository.save(new PurchaseOrder(productId, buyer));
    }

    @Transactional
    public void decreasePessimistic(Long productId, String buyer) {
        Product product = productRepository.findByIdForUpdate(productId).orElseThrow();
        product.decrease();
        orderRepository.save(new PurchaseOrder(productId, buyer));
    }

    /** 시도마다 트랜잭션을 새로 열어야 최신 값을 다시 읽습니다. 그래서 반복문 안에 TransactionTemplate. */
    public void decreaseOptimistic(Long productId, String buyer) {
        for (int attempt = 1; ; attempt++) {
            try {
                transactionTemplate.executeWithoutResult(status -> {
                    Product product = productRepository.findById(productId).orElseThrow();
                    product.decrease();
                    orderRepository.save(new PurchaseOrder(productId, buyer));
                });
                return;
            } catch (OptimisticLockingFailureException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw e;
                }
            }
        }
    }
}
