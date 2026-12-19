package com.example.stocklab.decr.application.port.out;

public interface StockDbPort {

    int stock(long productId);

    int decreaseIfInStock(long productId);

    void insertOrder(long productId);
}
