package com.example.stocklab.domain;

public class SoldOutException extends RuntimeException {
    public SoldOutException(Long productId) {
        super("품절 : " + productId);
    }
}
