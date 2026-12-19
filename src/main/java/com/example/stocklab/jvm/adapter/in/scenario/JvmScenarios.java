package com.example.stocklab.jvm.adapter.in.scenario;

import com.example.stocklab.jvm.application.SyncBuyService;
import com.example.stocklab.jvm.application.port.in.SyncBuyUseCase;
import com.example.stocklab.jvm.domain.Server;
import com.example.stocklab.jvm.domain.SoldOutException;
import com.example.stocklab.lab.ScenarioBook;
import com.example.stocklab.lab.Tally;
import com.example.stocklab.lab.TxTrace;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** synchronized 시나리오. */
@Component
public class JvmScenarios extends ScenarioBook {

    private final SyncBuyUseCase buy;

    public JvmScenarios(SyncBuyUseCase buy, Lab lab) {
        super(lab);
        this.buy = buy;

        add("sync-race", "두 명이 동시에", "synchronized 만",
                "구매A 가 synchronized 안에서 재고를 읽는 동안 구매B 는?", this::syncRace);
        add("tx-race", "두 명이 동시에", "synchronized + @Transactional",
                "구매A 가 synchronized 를 나왔는데 아직 커밋 전이면, 구매B 는 무슨 재고를 읽나?", this::txRace);
        add("servers-race", "두 명이 동시에", "서버 두 대에서 synchronized",
                "구매A 는 서버A, 구매B 는 서버B 로 들어오면?", this::serversRace);
        add("sync-load", "1,000명이 동시에", "synchronized 만, 1,000명",
                "서버 한 대, 트랜잭션 없이 synchronized 만 걸면?", this::syncLoad);
        add("tx-load", "1,000명이 동시에", "synchronized + @Transactional, 1,000명",
                "같은 synchronized 에 @Transactional 만 붙이면?", this::txLoad);
        add("servers-load", "1,000명이 동시에", "서버 두 대, 1,000명",
                "요청을 서버A, 서버B 에 번갈아 보내면?", this::serversLoad);
    }

    @Override
    protected String feature() {
        return "synchronized";
    }

    @Override
    protected boolean isSoldOut(Throwable e) {
        return e instanceof SoldOutException;
    }

    @Override
    protected void resetFeature(int stock) {
    }

    @Override
    public Map<String, Object> snapshot() {
        return baseSnapshot();
    }

    private Outcome syncRace() {
        prepare(10);
        gate.arm(SyncBuyService.AFTER_READ, "구매A");
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.buy(ID));
        gate.awaitArrival(SyncBuyService.AFTER_READ, "구매A");
        Thread b = buyer(tally, "구매B", () -> buy.buy(ID));
        sleep(300);
        timeline.log("구매B 는 synchronized 앞에서 기다리는 중. 구매A 를 보냄");
        gate.release(SyncBuyService.AFTER_READ, "구매A");
        joinAll(a, b);
        return new Outcome(measure("synchronized (2명)", 10, 2, 2, 0, tally),
                "구매B 는 구매A 가 다 저장하고 나간 뒤에 들어와서 9 를 읽었습니다.");
    }

    private Outcome txRace() {
        prepare(10);
        gate.arm(TxTrace.BEFORE_COMMIT, "구매A");
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.buyInTransaction(ID));
        gate.awaitArrival(TxTrace.BEFORE_COMMIT, "구매A");
        timeline.log("구매A 는 synchronized 를 나왔지만 커밋 직전에 멈춰 있음. 구매B 출발");
        Thread b = buyer(tally, "구매B", () -> buy.buyInTransaction(ID));
        sleep(500);
        timeline.log("구매B 는 커밋 안 된 9 대신 10 을 읽었고, 같은 행을 UPDATE 하려다 구매A 의 행 락에서 기다리는 중. 구매A 커밋");
        gate.release(TxTrace.BEFORE_COMMIT, "구매A");
        joinAll(a, b);
        return new Outcome(measure("synchronized + @Transactional (2명)", 10, 2, 2, 0, tally),
                "락은 메서드가 끝날 때 풀리고 커밋은 그 뒤라, 구매B 가 커밋 전의 옛 재고 10 을 읽었습니다. "
                        + "synchronized 를 @Transactional 바깥에 두거나(트랜잭션을 synchronized 안에서 열기) DB 가 줄을 세우게 해야 합니다.");
    }

    private Outcome serversRace() {
        prepare(10);
        gate.arm(SyncBuyService.AFTER_READ, "구매A");
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.buyOn(Server.A, ID));
        gate.awaitArrival(SyncBuyService.AFTER_READ, "구매A");
        Thread b = buyer(tally, "구매B", () -> buy.buyOn(Server.B, ID));
        joinAll(b);
        timeline.log("구매B 는 서버B 의 synchronized 라 안 기다리고 끝남. 구매A 를 보냄");
        gate.release(SyncBuyService.AFTER_READ, "구매A");
        joinAll(a);
        return new Outcome(measure("서버 두 대 synchronized (2명)", 10, 2, 2, 0, tally),
                "synchronized 는 서버(JVM) 하나 안에서만 줄을 세웁니다. 서버B 의 요청은 서버A 의 락을 모릅니다.");
    }

    private Outcome syncLoad() {
        return new Outcome(fire("synchronized", REQUESTS, THREADS, STOCK, () -> buy.buy(ID)),
                "한 번에 한 요청만 읽고 저장하고 나가니 서버 한 대에서는 맞습니다.");
    }

    private Outcome txLoad() {
        return new Outcome(fire("synchronized + @Transactional", REQUESTS, THREADS, STOCK, () -> buy.buyInTransaction(ID)),
                "락이 풀린 뒤 커밋되기 전 틈에 다음 요청이 옛 재고를 읽습니다. synchronized 를 붙였는데도 한 대에서 틀립니다.");
    }

    private Outcome serversLoad() {
        AtomicInteger turn = new AtomicInteger();
        return new Outcome(fire("서버 두 대 synchronized", REQUESTS, THREADS, STOCK,
                        () -> buy.buyOn(turn.getAndIncrement() % 2 == 0 ? Server.A : Server.B, ID)),
                "서버마다 줄이 따로라 두 서버에서 한 명씩 동시에 들어옵니다. 한 대에서 맞던 코드가 두 대에서 다시 틀립니다.");
    }
}
