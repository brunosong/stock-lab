package com.example.stocklab.basic.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * JPA 로 짤 때의 상품. @Version 을 붙이면 JPA 가 UPDATE 마다 "WHERE version = 읽은 버전" 을 붙이고 버전을 올립니다.
 * 낙관적 락이 아닌 메서드(비관적 락, 조건부 UPDATE)에는 영향이 없습니다.
 */
@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private int stock;

    @Version
    private Long version;

    protected Product() {
    }

    public Product(String name, int stock) {
        this.name = name;
        this.stock = stock;
    }

    public void decrease() {
        if (stock <= 0) {
            throw new SoldOutException(id);
        }
        stock--;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getStock() {
        return stock;
    }
}
