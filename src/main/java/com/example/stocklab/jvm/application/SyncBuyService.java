package com.example.stocklab.jvm.application;

import com.example.stocklab.jvm.application.port.in.SyncBuyUseCase;
import com.example.stocklab.jvm.application.port.out.StockDbPort;
import com.example.stocklab.jvm.domain.Product;
import com.example.stocklab.jvm.domain.Server;
import com.example.stocklab.lab.Gate;
import com.example.stocklab.lab.Timeline;
import com.example.stocklab.lab.TxTrace;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.Map;

/**
 * JVM 안에서 줄을 세우는 방법. 서버 한 대에서는 맞고, @Transactional 과 같이 쓰거나 서버가 두 대면 틀립니다.
 */
@Service
public class SyncBuyService implements SyncBuyUseCase {

    public static final String AFTER_READ = "재고 읽은 뒤";

    private final Map<Server, SynchronizedBuyer> servers = new EnumMap<>(Server.class);
    private final StockDbPort db;
    private final Gate gate;
    private final Timeline timeline;
    private final TxTrace tx;

    public SyncBuyService(StockDbPort db, Gate gate, Timeline timeline, TxTrace tx) {
        this.db = db;
        this.gate = gate;
        this.timeline = timeline;
        this.tx = tx;
        for (Server server : Server.values()) {
            servers.put(server, new SynchronizedBuyer(server, db, gate, timeline));
        }
    }

    @Override
    public void buy(long productId) {
        buyOn(Server.A, productId);
    }

    @Override
    public void buyOn(Server server, long productId) {
        timeline.log(server.label() + " 의 synchronized buy() 부름");
        servers.get(server).buy(productId);
    }

    /**
     * 프록시가 트랜잭션을 열고 이 메서드를 부릅니다. synchronized 는 이 메서드 안쪽만 감쌉니다.
     * 메서드가 끝나 락이 풀린 다음에 프록시가 커밋하니, 그 틈에 다음 스레드가 들어와 커밋 전 옛 재고를 읽습니다.
     */
    @Override
    @Transactional
    public synchronized void buyInTransaction(long productId) {
        tx.trace();
        timeline.log("synchronized 안에 들어옴 (트랜잭션은 이미 열림)");
        Product product = db.find(productId);
        gate.pass(AFTER_READ);
        db.updateStock(product.decreased());
        db.insertOrder(productId);
        timeline.log("synchronized 나감. 아직 커밋 전");
    }
}
