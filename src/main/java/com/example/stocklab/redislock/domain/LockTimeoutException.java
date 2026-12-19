package com.example.stocklab.redislock.domain;

/** 기다리는 시간 안에 락을 못 잡음. 재고가 남아 있어도 못 산 것입니다. */
public class LockTimeoutException extends RuntimeException {

    public LockTimeoutException(String key, long waitMs) {
        super(key + " 를 " + waitMs + "ms 기다려도 못 잡음");
    }
}
