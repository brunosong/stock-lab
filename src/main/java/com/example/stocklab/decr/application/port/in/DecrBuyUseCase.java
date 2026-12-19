package com.example.stocklab.decr.application.port.in;

import com.example.stocklab.decr.domain.DecrOptions;

public interface DecrBuyUseCase {

    /** Redis DECR 로 먼저 수량을 걸러 내고, 통과한 요청만 DB 에 씁니다. */
    void buy(long productId, DecrOptions options);

    /** Redis 숫자를 DB 재고로 다시 채웁니다. 키가 사라졌거나 어긋났을 때. */
    void refill(long productId);
}
