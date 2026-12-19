package com.example.stocklab.redislock.domain;

/** 품절은 정상 결과입니다. 락 충돌 같은 실패와 나눠 세려고 예외를 따로 둡니다. */
public class SoldOutException extends RuntimeException {

    public SoldOutException(long productId) {
        super("품절: " + productId);
    }
}
