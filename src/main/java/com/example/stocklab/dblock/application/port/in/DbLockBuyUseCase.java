package com.example.stocklab.dblock.application.port.in;

/** DB 가 줄을 세우는 세 가지 방법. */
public interface DbLockBuyUseCase {

    /** SELECT ... FOR UPDATE 로 읽을 때부터 행을 잠급니다. 커밋할 때 풀립니다. */
    void pessimistic(long productId);

    /** UPDATE ... SET stock = stock - 1 WHERE stock > 0. 확인과 차감을 쿼리 한 줄에서. */
    void conditional(long productId);

    /** 잠그지 않고 읽은 뒤, 저장할 때 버전이 그대로인지 봅니다. 바뀌었으면 처음부터 다시. 최대 maxAttempts 번. */
    void optimistic(long productId, int maxAttempts);
}
