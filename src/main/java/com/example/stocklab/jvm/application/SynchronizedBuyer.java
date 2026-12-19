package com.example.stocklab.jvm.application;

import com.example.stocklab.jvm.application.port.out.StockDbPort;
import com.example.stocklab.jvm.domain.Product;
import com.example.stocklab.jvm.domain.Server;
import com.example.stocklab.lab.Gate;
import com.example.stocklab.lab.Timeline;

/**
 * 서버 한 대 몫의 "synchronized 로 사기". 빈이 아니라 서버마다 new 로 하나씩 만듭니다.
 * synchronized 는 이 객체 하나에 줄을 세웁니다. 다른 객체(다른 서버)에서 들어온 요청은 모릅니다.
 */
public class SynchronizedBuyer {

    private final Server server;
    private final StockDbPort db;
    private final Gate gate;
    private final Timeline timeline;

    public SynchronizedBuyer(Server server, StockDbPort db, Gate gate, Timeline timeline) {
        this.server = server;
        this.db = db;
        this.gate = gate;
        this.timeline = timeline;
    }

    /** 트랜잭션이 없으니 SELECT, UPDATE, INSERT 가 각각 바로 커밋됩니다. 락이 풀릴 때는 이미 다 커밋된 뒤입니다. */
    public synchronized void buy(long productId) {
        timeline.log(server.label() + " synchronized 안에 들어옴");
        Product product = db.find(productId);
        gate.pass(SyncBuyService.AFTER_READ);
        db.updateStock(product.decreased());
        db.insertOrder(productId);
        timeline.log(server.label() + " synchronized 나감 (SQL 마다 이미 자동 커밋됨)");
    }
}
