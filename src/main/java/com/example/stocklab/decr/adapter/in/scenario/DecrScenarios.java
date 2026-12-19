package com.example.stocklab.decr.adapter.in.scenario;

import com.example.stocklab.decr.adapter.out.redis.RedisStockCounterAdapter;
import com.example.stocklab.decr.application.DecrBuyService;
import com.example.stocklab.decr.application.port.in.DecrBuyUseCase;
import com.example.stocklab.decr.application.port.out.StockCounterPort;
import com.example.stocklab.decr.domain.DecrOptions;
import com.example.stocklab.decr.domain.SoldOutException;
import com.example.stocklab.lab.RedisPeek;
import com.example.stocklab.lab.ScenarioBook;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Redis DECR 시나리오. 빠른 것과 어긋나는 경우들. */
@Component
public class DecrScenarios extends ScenarioBook {

    private static final String KEY = RedisStockCounterAdapter.key(ID);

    private final DecrBuyUseCase buy;
    private final DecrBuyService service;
    private final StockCounterPort counter;
    private final RedisPeek peek;

    public DecrScenarios(DecrBuyUseCase buy, DecrBuyService service, StockCounterPort counter, RedisPeek peek, Lab lab) {
        super(lab);
        this.buy = buy;
        this.service = service;
        this.counter = counter;
        this.peek = peek;

        add("normal", "빠른 경우", "DECR 로 앞에서 거르기",
                "Redis 에서 100명만 통과시키면 DB 는 몇 번 쓰고, 얼마나 걸리나?", () -> load(DecrOptions.NORMAL,
                        "가장 빠릅니다. DB 쓰기는 통과한 100건뿐이고 900건은 Redis 에서 돌려보냈습니다. "
                                + "Redis 숫자는 0 아래로 내려가 있습니다. 품절 요청도 DECR 은 했으니까요."));
        add("fail", "어긋나는 경우", "DB 쓰기 실패, 안 되돌림",
                "DB 쓰기가 10번에 1번 실패하고 Redis 는 그대로 두면?", () -> load(new DecrOptions(10, false, 0),
                        "Redis 는 100명을 내줬는데 그중 10명이 DB 에서 실패했습니다. Redis 는 품절인데 DB 에는 재고가 남았습니다."));
        add("fail-compensate", "어긋나는 경우", "DB 쓰기 실패, INCR 로 되돌림",
                "실패하면 INCR 로 하나 돌려놓으면 다 팔리나?", () -> load(new DecrOptions(10, true, 0),
                        "되돌린 숫자를 뒤에 온 요청이 가져가면 맞고, 이미 숫자가 0 아래로 많이 내려간 뒤 되돌리면(-300 → -299) 아무도 못 가져갑니다. "
                                + "돌릴 때마다 다를 수 있습니다."));
        add("crash", "어긋나는 경우", "DECR 직후 서버가 죽음",
                "DECR 을 통과한 뒤 DB 에 가기 전에 서버가 죽으면?", () -> load(new DecrOptions(0, true, 50),
                        "죽은 서버는 되돌리기 코드도 못 돌립니다. Redis 만 줄고 DB 는 그대로라 2개가 안 팔렸습니다. "
                                + "주기적으로 DB 와 맞춰 보는 작업(대사)이 따로 있어야 합니다."));
        add("key-lost", "어긋나는 경우", "Redis 키가 사라지면",
                "Redis 가 재시작돼 stock:product:1 이 없어지면?", this::keyLost);
        add("refill", "어긋나는 경우", "사라진 키를 DB 재고로 다시 채우면",
                "키가 없어진 뒤 DB 재고로 다시 SET 하고 받으면?", this::refill);
    }

    @Override
    protected String feature() {
        return "Redis DECR";
    }

    @Override
    protected boolean isSoldOut(Throwable e) {
        return e instanceof SoldOutException;
    }

    @Override
    protected void resetFeature(int stock) {
        counter.set(ID, stock);
        service.resetCounts();
    }

    @Override
    protected Map<String, Object> extra() {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("Redis " + KEY, peek.describe(KEY));
        extra.put("DB 쓰기 시도", service.dbWrites());
        return extra;
    }

    @Override
    public Map<String, Object> snapshot() {
        Map<String, Object> state = baseSnapshot();
        state.putAll(extra());
        return state;
    }

    private Outcome load(DecrOptions options, String verdict) {
        return new Outcome(fire("Redis DECR (" + options + ")", REQUESTS, THREADS, STOCK, () -> buy.buy(ID, options)), verdict);
    }

    private Outcome keyLost() {
        prepare(STOCK);
        peek.clear(KEY);
        timeline.log("Redis 키를 지움 (재시작, 메모리 부족으로 밀려남 등). DB 재고는 100");
        return new Outcome(shoot("Redis DECR (키 없음)", 20, 5, STOCK, () -> buy.buy(ID, DecrOptions.NORMAL)),
                "키가 없으면 DECR 은 0 에서 빼서 -1 을 줍니다. 재고가 100개인데 모두 품절을 받았습니다.");
    }

    private Outcome refill() {
        prepare(STOCK);
        peek.clear(KEY);
        timeline.log("Redis 키를 지움. DB 재고는 100");
        buy.refill(ID);
        return new Outcome(shoot("Redis DECR (다시 채운 뒤)", REQUESTS, THREADS, STOCK, () -> buy.buy(ID, DecrOptions.NORMAL)),
                "DB 를 기준으로 다시 채우니 맞습니다. 채우는 동안 들어온 요청이 있으면 그 사이 숫자가 또 어긋날 수 있어서, "
                        + "실제로는 판매를 잠깐 막고 채우거나 SET NX 로 한 번만 채웁니다.");
    }
}
