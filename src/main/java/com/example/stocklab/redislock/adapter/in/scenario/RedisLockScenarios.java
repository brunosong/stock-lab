package com.example.stocklab.redislock.adapter.in.scenario;

import com.example.stocklab.lab.RedisPeek;
import com.example.stocklab.lab.ScenarioBook;
import com.example.stocklab.lab.Tally;
import com.example.stocklab.redislock.adapter.out.redis.SpinLockAdapter;
import com.example.stocklab.redislock.application.RedisLockBuyService;
import com.example.stocklab.redislock.application.port.in.RedisLockBuyUseCase;
import com.example.stocklab.redislock.domain.LockOptions;
import com.example.stocklab.redislock.domain.SoldOutException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.example.stocklab.redislock.application.RedisLockBuyService.redissonKey;
import static com.example.stocklab.redislock.application.RedisLockBuyService.spinKey;

/** Redis 분산 락 시나리오. */
@Component
public class RedisLockScenarios extends ScenarioBook {

    private final RedisLockBuyUseCase buy;
    private final RedisLockBuyService service;
    private final SpinLockAdapter spin;
    private final RedisPeek peek;

    public RedisLockScenarios(RedisLockBuyUseCase buy, RedisLockBuyService service, SpinLockAdapter spin,
                              RedisPeek peek, Lab lab) {
        super(lab);
        this.buy = buy;
        this.service = service;
        this.spin = spin;
        this.peek = peek;

        add("redisson-race", "Redisson", "락을 잡은 동안 다음 사람은",
                "구매A 가 락 안에서 0.5초 일하는 동안 구매B 는?", this::redissonRace);
        add("redisson-lease", "Redisson", "쥐는 시간이 작업보다 짧으면",
                "쥐는 시간 300ms, 작업 800ms 면 락이 작업 도중에 풀리나?", () -> redissonLease(true));
        add("redisson-unlock", "Redisson", "같은 조건에서 그냥 unlock()",
                "isHeldByCurrentThread() 확인 없이 unlock() 하면?", () -> redissonLease(false));
        add("spin-race", "직접 짠 락 (SET NX PX)", "못 잡으면 다시 SET",
                "구매A 가 0.3초 쥐는 동안 구매B 는 SET 을 몇 번 보내나?", this::spinRace);
        add("spin-del", "직접 짠 락 (SET NX PX)", "쥐는 시간이 짧고 그냥 DEL",
                "구매A 의 락이 만료돼 구매B 가 잡았는데, 구매A 가 끝나며 그냥 DEL 하면?", () -> spinThree(false));
        add("spin-lua", "직접 짠 락 (SET NX PX)", "같은 조건에서 Lua 로 내 것만 DEL",
                "내 표지일 때만 지우면 구매C 는?", () -> spinThree(true));
        add("redisson-load", "1,000명이 동시에", "Redisson, 기본값",
                "대기 10초, 쥐는 시간 3초로 1,000건이면?", () -> load("Redisson (기본값)",
                        () -> buy.withRedisson(ID, LockOptions.DEFAULT),
                        "맞지만 느립니다. 락을 잡은 요청은 품절이어도 하나씩 DB 에 갑니다. 줄을 Redis 에서 세울 뿐 DB 부하는 안 줄어듭니다."));
        add("redisson-load-wait", "1,000명이 동시에", "Redisson, 대기 50ms",
                "락을 50ms 만 기다리면?", () -> load("Redisson (대기 50ms)",
                        () -> buy.withRedisson(ID, new LockOptions(50, 3_000, 0, true)),
                        "줄이 길어 대기 시간 안에 못 잡은 요청이 실패했습니다. 재고가 남았는데도 못 산 것입니다."));
        add("spin-load", "1,000명이 동시에", "직접 짠 락, 기본값",
                "SET NX PX 와 재시도로 1,000건이면 SET 을 몇 번 보내나?", () -> load("직접 짠 락 (기본값)",
                        () -> buy.withSpinLock(ID, LockOptions.DEFAULT),
                        "맞지만 SET 을 요청 수보다 훨씬 많이 보냅니다. 풀렸는지 모르니 계속 두드립니다. Redisson 이 pub/sub 으로 기다리는 이유입니다."));
    }

    @Override
    protected String feature() {
        return "Redis 분산 락";
    }

    @Override
    protected boolean isSoldOut(Throwable e) {
        return e instanceof SoldOutException;
    }

    @Override
    protected void resetFeature(int stock) {
        peek.clear(redissonKey(ID), spinKey(ID));
        spin.resetCount();
        service.resetOverlaps();
    }

    @Override
    protected Map<String, Object> extra() {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("SET 보낸 횟수", spin.setCommands());
        extra.put("락 안에 둘 이상 있던 횟수", service.overlaps());
        return extra;
    }

    @Override
    public Map<String, Object> snapshot() {
        Map<String, Object> state = baseSnapshot();
        state.put("Redis " + redissonKey(ID) + " (Redisson)", peek.describe(redissonKey(ID)));
        state.put("Redis " + spinKey(ID) + " (직접 짠 락)", peek.describe(spinKey(ID)));
        state.putAll(extra());
        return state;
    }

    private Outcome load(String method, Runnable action, String verdict) {
        return new Outcome(fire(method, REQUESTS, THREADS, STOCK, action), verdict);
    }

    private Outcome redissonRace() {
        prepare(10);
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.withRedisson(ID, LockOptions.DEFAULT.withWork(500)));
        waitUntil(() -> peek.exists(redissonKey(ID)), 3_000);
        Thread b = buyer(tally, "구매B", () -> buy.withRedisson(ID, LockOptions.DEFAULT));
        joinAll(a, b);
        return new Outcome(measure("Redisson (2명)", 10, 2, 2, 0, tally),
                "구매B 는 구매A 가 커밋하고 unlock 한 뒤에 잡았습니다. 기다리는 동안 SET 을 두드리지 않고 풀렸다는 알림을 기다립니다.");
    }

    private Outcome redissonLease(boolean safeUnlock) {
        prepare(10);
        LockOptions options = new LockOptions(5_000, 300, 800, safeUnlock);
        Tally tally = tally();
        timeline.log("둘 다 " + options);
        Thread a = buyer(tally, "구매A", () -> buy.withRedisson(ID, options));
        waitUntil(() -> peek.exists(redissonKey(ID)), 3_000);
        Thread b = buyer(tally, "구매B", () -> buy.withRedisson(ID, options));
        joinAll(a, b);
        String verdict = safeUnlock
                ? "쥐는 시간 300ms 가 지나 락이 사라지자 구매B 가 잡고 들어왔고, 둘 다 재고 10 을 읽었습니다. 쥐는 시간은 작업보다 넉넉히 잡거나, "
                + "쥐는 시간을 안 주고(tryLock(대기, 단위)) 와치독이 작업이 끝날 때까지 연장하게 둡니다."
                : "갱신 손실에 더해, 끝난 뒤 unlock() 이 남의(또는 이미 사라진) 락을 풀려다 IllegalMonitorStateException 을 냈습니다. "
                + "finally 에서 난 예외가 성공을 덮어써서 사용자는 실패를 봤는데 주문은 들어갔습니다.";
        return new Outcome(measure("Redisson 쥐는 시간 < 작업" + (safeUnlock ? "" : ", 그냥 unlock"), 10, 2, 2, 0, tally), verdict);
    }

    private Outcome spinRace() {
        prepare(10);
        Tally tally = tally();
        Thread a = buyer(tally, "구매A", () -> buy.withSpinLock(ID, LockOptions.DEFAULT.withWork(300)));
        waitUntil(() -> peek.exists(spinKey(ID)), 3_000);
        Thread b = buyer(tally, "구매B", () -> buy.withSpinLock(ID, LockOptions.DEFAULT));
        joinAll(a, b);
        return new Outcome(measure("직접 짠 락 (2명)", 10, 2, 2, 0, tally),
                "맞습니다. 다만 구매B 는 기다리는 동안 SET 을 " + (spin.setCommands() - 1) + "번 보냈습니다.");
    }

    /**
     * 쥐는 시간 500ms. 구매A 는 700ms 일하고, 구매B 는 400ms, 구매C 는 바로 끝납니다.
     * 0ms 구매A 잡음 → 500ms 만료, 구매B 잡음 → 700ms 구매A 끝나며 풀기 → (그냥 DEL 이면 구매B 의 락이 지워져) 구매C 잡음.
     */
    private Outcome spinThree(boolean safeUnlock) {
        prepare(10);
        LockOptions base = new LockOptions(5_000, 500, 0, safeUnlock);
        Tally tally = tally();
        timeline.log("쥐는 시간 500ms. 작업 구매A 700ms, 구매B 400ms, 구매C 0ms. " + (safeUnlock ? "Lua 로 풀기" : "그냥 DEL"));
        Thread a = buyer(tally, "구매A", () -> buy.withSpinLock(ID, base.withWork(700)));
        waitUntil(() -> peek.exists(spinKey(ID)), 3_000);
        Thread b = buyer(tally, "구매B", () -> buy.withSpinLock(ID, base.withWork(400)));
        sleep(600);
        Thread c = buyer(tally, "구매C", () -> buy.withSpinLock(ID, base));
        joinAll(a, b, c);
        int overlaps = service.overlaps();
        String verdict = safeUnlock
                ? "겹쳐 들어온 건 " + overlaps + "번(구매A 의 쥐는 시간이 짧아서 생긴 구매B). 구매A 는 구매B 의 락을 못 지웠고, 구매C 는 구매B 가 풀 때까지 기다렸습니다. "
                + "Lua 는 남의 락을 지우는 것은 막지만, 쥐는 시간이 작업보다 짧은 것 자체는 못 막습니다."
                : "겹쳐 들어온 건 " + overlaps + "번. 구매A 가 끝나며 구매B 의 락을 지워서, 구매B 가 일하는 중에 구매C 까지 들어왔습니다.";
        return new Outcome(measure("직접 짠 락 3명, " + (safeUnlock ? "Lua DEL" : "그냥 DEL"), 10, 3, 3, 0, tally), verdict);
    }
}
