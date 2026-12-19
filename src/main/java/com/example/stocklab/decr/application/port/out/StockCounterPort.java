package com.example.stocklab.decr.application.port.out;

/** 앞단에서 수량을 세는 숫자. Redis 가 명령을 하나씩 처리하니 decrement 결과는 요청마다 다릅니다. */
public interface StockCounterPort {

    void set(long productId, int stock);

    long decrement(long productId);

    void increment(long productId);
}
