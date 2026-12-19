package com.example.stocklab.dblock.adapter.in.scenario;

import com.example.stocklab.dblock.application.DbLockBuyService;
import com.example.stocklab.dblock.application.port.in.DbLockBuyUseCase;
import com.example.stocklab.dblock.domain.SoldOutException;
import com.example.stocklab.lab.ScenarioBook;
import com.example.stocklab.lab.Tally;
import org.springframework.stereotype.Component;

import java.util.Map;

/** DB 락 세 가지 시나리오. */
@Component
public class DbLockScenarios extends ScenarioBook {

    private final DbLockBuyUseCase buy;

    public DbLockScenarios(DbLockBuyUseCase buy, Lab lab) {
        super(lab);
        this.buy = buy;

        add("pessimistic-race", "두 명이 동시에", "비관적 락: FOR UPDATE",
                "구매A 가 FOR UPDATE 로 행을 잡고 있으면 구매B 는 어디서 기다리나?", this::pessimisticRace);
        add("conditional-race", "두 명이 동시에", "조건부 UPDATE, 마지막 1개",
                "재고 1개에 두 명이 동시에 stock = stock - 1 WHERE stock > 0 을 보내면?", this::conditionalRace);
        add("optimistic-race", "두 명이 동시에", "낙관적 락: 버전 충돌과 재시도",
                "둘 다 버전 0 으로 읽고 저장하면, 늦은 쪽은 어떻게 되나?", this::optimisticRace);
        add("pessimistic-load", "1,000명이 동시에", "비관적 락, 1,000명",
                "FOR UPDATE 로 1,000건을 줄 세우면?", () -> load("비관적 락", () -> buy.pessimistic(ID),
                        "모두 FOR UPDATE 에서 한 줄로 기다렸습니다. 커넥션 풀을 늘려도 같은 행 하나를 기다리니 빨라지지 않습니다."));
        add("conditional-load", "1,000명이 동시에", "조건부 UPDATE, 1,000명",
                "쿼리 한 줄로 확인과 차감을 하면?", () -> load("조건부 UPDATE", () -> buy.conditional(ID),
                        "앱이 재고를 읽어 오지 않으니 옛 값을 볼 틈이 없습니다. 보통 비관적 락보다 짧게 끝납니다."));
        add("optimistic-load-1", "1,000명이 동시에", "낙관적 락, 재시도 없음 (@Version 만)",
                "락 없음 코드에 버전 검사만 붙이고 재시도는 안 하면?", () -> load("낙관적 락 (1번)", () -> buy.optimistic(ID, 1),
                        "더 팔리지는 않지만, 재고가 남았는데도 충돌로 실패한 사람이 많습니다."));
        add("optimistic-load-10", "1,000명이 동시에", "낙관적 락, 10번까지 재시도",
                "충돌하면 10번까지 다시 하면?", () -> load("낙관적 락 (10번)", () -> buy.optimistic(ID, 10),
                        "재시도로 대부분 살아나지만 10번 다 지면 실패로 끝납니다. 돌릴 때마다 실패 건수가 다릅니다."));
        add("optimistic-load-100", "1,000명이 동시에", "낙관적 락, 100번까지 재시도",
                "100번까지 다시 하면?", () -> load("낙관적 락 (100번)", () -> buy.optimistic(ID, 100),
                        "실패는 거의 없어지지만 재시도만큼 DB 를 더 두드립니다. 충돌이 잦은 선착순에는 맞지 않습니다."));
    }

    @Override
    protected String feature() {
        return "DB 락";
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

    private Outcome load(String method, Runnable action, String verdict) {
        return new Outcome(fire(method, REQUESTS, THREADS, STOCK, action), verdict);
    }

    private Outcome pessimisticRace() {
        prepare(10);
        gate.arm(DbLockBuyService.AFTER_READ, "구매A");
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.pessimistic(ID));
        gate.awaitArrival(DbLockBuyService.AFTER_READ, "구매A");
        Thread b = buyer(tally, "구매B", () -> buy.pessimistic(ID));
        sleep(500);
        timeline.log("구매B 는 FOR UPDATE 를 보냈지만 답을 못 받고 DB 에서 기다리는 중. 구매A 를 보냄");
        gate.release(DbLockBuyService.AFTER_READ, "구매A");
        joinAll(a, b);
        return new Outcome(measure("비관적 락 (2명)", 10, 2, 2, 0, tally),
                "구매B 의 SELECT 는 구매A 가 커밋해서 락이 풀린 뒤에야 답을 받았고, 그래서 9 를 읽었습니다.");
    }

    private Outcome conditionalRace() {
        prepare(1);
        gate.arm(DbLockBuyService.AFTER_UPDATE, "구매A");
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.conditional(ID));
        gate.awaitArrival(DbLockBuyService.AFTER_UPDATE, "구매A");
        Thread b = buyer(tally, "구매B", () -> buy.conditional(ID));
        sleep(500);
        timeline.log("구매A 는 1 → 0 으로 바꿨고 아직 커밋 전. 구매B 의 UPDATE 는 같은 행에서 기다리는 중. 구매A 를 보냄");
        gate.release(DbLockBuyService.AFTER_UPDATE, "구매A");
        joinAll(a, b);
        return new Outcome(measure("조건부 UPDATE (2명, 재고 1)", 1, 2, 2, 0, tally),
                "구매B 의 UPDATE 는 기다렸다가 커밋된 최신 값(0)으로 stock > 0 을 다시 봐서 0행, 품절이 됐습니다.");
    }

    private Outcome optimisticRace() {
        prepare(10);
        gate.arm(DbLockBuyService.AFTER_READ, "구매A");
        gate.arm(DbLockBuyService.AFTER_READ, "구매B");
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.optimistic(ID, 10));
        gate.awaitArrival(DbLockBuyService.AFTER_READ, "구매A");
        Thread b = buyer(tally, "구매B", () -> buy.optimistic(ID, 10));
        gate.awaitArrival(DbLockBuyService.AFTER_READ, "구매B");
        timeline.log("둘 다 재고 10, 버전 0 으로 읽음. 구매A 먼저 저장");
        gate.release(DbLockBuyService.AFTER_READ, "구매A");
        joinAll(a);
        timeline.log("구매B 저장");
        gate.release(DbLockBuyService.AFTER_READ, "구매B");
        joinAll(b);
        return new Outcome(measure("낙관적 락 (2명)", 10, 2, 2, 0, tally),
                "구매B 의 UPDATE 는 WHERE version = 0 에 걸려 0행이었고, 롤백한 뒤 새로 읽어(9, 버전 1) 다시 해서 성공했습니다.");
    }
}
