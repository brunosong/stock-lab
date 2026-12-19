package com.example.stocklab.basic.repository;

import com.example.stocklab.basic.domain.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    long countByProductId(Long productId);
}
