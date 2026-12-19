package com.example.stocklab.jvm.application.port.in;

import com.example.stocklab.jvm.domain.Server;

public interface SyncBuyUseCase {

    /** synchronized 만. 트랜잭션이 없어서 SQL 한 줄마다 자동 커밋됩니다. 서버A 에서 돕니다. */
    void buy(long productId);

    /** 같은 코드를 어느 서버에서 돌릴지 고릅니다. */
    void buyOn(Server server, long productId);

    /** synchronized 와 @Transactional 을 같이. 락은 메서드가 끝날 때 풀리고 커밋은 그 뒤에 됩니다. */
    void buyInTransaction(long productId);
}
