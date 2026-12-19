package com.example.stocklab.basic.domain;

public class SoldOutException extends RuntimeException {

    public SoldOutException(Long productId) {
        super("품절: " + productId);
    }
}
