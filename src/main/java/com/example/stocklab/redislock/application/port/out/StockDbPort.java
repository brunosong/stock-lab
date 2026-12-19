package com.example.stocklab.redislock.application.port.out;

import com.example.stocklab.redislock.domain.Product;

public interface StockDbPort {

    Product find(long productId);

    /** 앱이 계산한 재고 숫자를 그대로 씁니다. stock = 56 처럼. */
    void updateStock(Product product);

    void insertOrder(long productId);
}
