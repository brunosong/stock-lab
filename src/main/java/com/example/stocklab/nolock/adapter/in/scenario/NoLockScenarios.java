package com.example.stocklab.nolock.adapter.in.scenario;

import com.example.stocklab.lab.ScenarioBook;
import com.example.stocklab.lab.Tally;
import com.example.stocklab.nolock.application.NoLockBuyService;
import com.example.stocklab.nolock.application.port.in.BuyUseCase;
import com.example.stocklab.nolock.domain.SoldOutException;
import org.springframework.stereotype.Component;

import java.util.Map;

/** 아무것도 안 한 버전의 시나리오. 화면처럼 유스케이스만 부릅니다. */
@Component
public class NoLockScenarios extends ScenarioBook {

    private final BuyUseCase buy;

    public NoLockScenarios(BuyUseCase buy, Lab lab) {
        super(lab);
        this.buy = buy;

        add("race", "두 명이 동시에", "두 명이 같은 재고를 읽으면",
                "구매A, 구매B 가 둘 다 재고 10 을 읽은 뒤 저장하면 재고는 몇이 되나?", this::race);
        add("load", "1,000명이 동시에", "재고 100 에 1,000명",
                "락 없이 요청 1,000건을 보내면 몇 개가 팔리나?", this::load);
    }

    @Override
    protected String feature() {
        return "락 없음";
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

    private Outcome race() {
        prepare(10);
        gate.arm(NoLockBuyService.AFTER_READ, "구매A");
        gate.arm(NoLockBuyService.AFTER_READ, "구매B");
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.buy(ID));
        gate.awaitArrival(NoLockBuyService.AFTER_READ, "구매A");
        Thread b = buyer(tally, "구매B", () -> buy.buy(ID));
        gate.awaitArrival(NoLockBuyService.AFTER_READ, "구매B");
        timeline.log("둘 다 재고 10 을 읽은 상태. 구매A 먼저 저장");
        gate.release(NoLockBuyService.AFTER_READ, "구매A");
        joinAll(a);
        timeline.log("구매B 저장");
        gate.release(NoLockBuyService.AFTER_READ, "구매B");
        joinAll(b);
        return new Outcome(measure("락 없음 (2명)", 10, 2, 2, 0, tally),
                "둘 다 10 을 읽고 9 를 저장해서, 구매A 가 뺀 하나가 구매B 의 저장에 덮였습니다(갱신 손실).");
    }

    private Outcome load() {
        return new Outcome(fire("락 없음", REQUESTS, THREADS, STOCK, () -> buy.buy(ID)),
                "여러 요청이 같은 숫자를 읽고 덮어써서 재고는 천천히 줄고, 그동안 주문은 계속 들어갑니다. "
                        + "재고 숫자만 보면 0 이라 정상처럼 보이니 주문 행 수로 세야 보입니다.");
    }
}
