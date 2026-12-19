package com.example.stocklab.basic.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "purchase_order")
public class PurchaseOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id")
    private Long productId;

    private String buyer;

    protected PurchaseOrder() {
    }

    public PurchaseOrder(Long productId, String buyer) {
        this.productId = productId;
        this.buyer = buyer;
    }
}
