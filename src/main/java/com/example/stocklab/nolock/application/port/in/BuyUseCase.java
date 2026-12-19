package com.example.stocklab.nolock.application.port.in;

public interface BuyUseCase {

    /** 재고를 읽고, 하나 빼서 저장하고, 주문을 넣습니다. 아무 락도 없습니다. */
    void buy(long productId);
}
