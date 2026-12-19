package com.example.stocklab.redislock.domain;

/** 재고를 가진 상품. 값만 들고 있고 DB 를 모릅니다. */
public record Product(long id, int stock) {

    /** 하나 뺀 새 상품. 남은 게 없으면 품절. */
    public Product decreased() {
        if (stock <= 0) {
            throw new SoldOutException(id);
        }
        return new Product(id, stock - 1);
    }
}
