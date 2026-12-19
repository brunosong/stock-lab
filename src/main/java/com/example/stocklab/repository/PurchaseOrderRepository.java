package com.example.stocklab.repository;

import com.example.stocklab.domain.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    long countByProductId(Long productId);
}
