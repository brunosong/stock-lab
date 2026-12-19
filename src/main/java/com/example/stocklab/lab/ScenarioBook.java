package com.example.stocklab.lab;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * 기능마다 하나씩 두는 시나리오 묶음의 바탕. 시나리오마다 처음 상태로 되돌린 뒤 정해진 순서대로 실행하고,
 * 끝났을 때 주문 행 수, 줄어든 재고, 성공 응답 수가 맞는지 봅니다.
 *
 * <p>기능 패키지는 이걸 상속해서 시나리오를 add 하고, 무엇이 품절인지(isSoldOut), 자기 Redis 키를
 * 되돌리는 법(resetFeature), 화면 "현재 상태" 표에 무엇을 보일지(snapshot)만 정합니다.
 *
 * <p>시나리오는 두 종류입니다.
 * <ul>
 *   <li>두세 명 재현: {@link Gate} 로 스레드를 세워 두고 풀어서, 어떤 순서로 겹치면 틀리는지 타임라인으로 봅니다.</li>
 *   <li>1,000명 부하: {@link #fire} 로 재고 100 에 요청 1,000건을 보내 숫자를 봅니다. 처음 3건만 타임라인에 적습니다.</li>
 * </ul>
 */
public abstract class ScenarioBook {

    public static final long ID = 1L;
    public static final int STOCK = 100;
    public static final int REQUESTS = 1_000;
    public static final int THREADS = 10;
    private static final int VERBOSE_REQUESTS = 3;

    /** 모든 기능이 1번 상품, 같은 DB, 같은 타임라인을 쓰니 시나리오는 한 번에 하나만 돕니다. */
    private static final Object RUNNING = new Object();

    public record Info(String id, String group, String title, String question) {
    }

    public record Outcome(LoadStats stats, String verdict) {
    }

    private record Scenario(Info info, Supplier<Outcome> body) {
    }

    private final Map<String, Scenario> scenarios = new LinkedHashMap<>();

    protected final LabDatabase database;
    protected final Gate gate;
    protected final Timeline timeline;
    private final ResultBoard board;

    protected ScenarioBook(Lab lab) {
        this.database = lab.database();
        this.gate = lab.gate();
        this.timeline = lab.timeline();
        this.board = lab.board();
    }

    /** 화면과 결과 표에 쓰는 기능 이름. */
    protected abstract String feature();

    /** 이 기능의 품절 예외인지. 기능마다 SoldOutException 이 따로 있습니다. */
    protected abstract boolean isSoldOut(Throwable e);

    /** DB 를 되돌린 뒤 부릅니다. 이 기능이 쓰는 Redis 키, 세는 숫자를 되돌립니다. */
    protected abstract void resetFeature(int stock);

    /** 1번 상품이 이 기능의 어디에 어떤 값으로 들어 있는지. 화면 위쪽 "현재 상태" 표입니다. */
    public abstract Map<String, Object> snapshot();

    /** 끝난 뒤 결과에 더 붙일 숫자. 기본은 없음. */
    protected Map<String, Object> extra() {
        return Map.of();
    }

    public List<Info> list() {
        return scenarios.values().stream().map(Scenario::info).toList();
    }

    public void reset(int stock) {
        synchronized (RUNNING) {
            prepare(stock);
        }
    }

    public ScenarioResult run(String id) {
        Scenario scenario = scenarios.get(id);
        if (scenario == null) {
            throw new IllegalArgumentException("없는 시나리오: " + id);
        }
        synchronized (RUNNING) {
            timeline.start(scenario.info().title());
            Outcome outcome;
            try {
                outcome = scenario.body().get();
            } finally {
                gate.clear();
            }
            return finish(id, scenario.info().title(), outcome);
        }
    }

    /** 화면 "동시에 보내기". 처음 상태로 되돌린 뒤 요청을 한꺼번에 보냅니다. */
    public ScenarioResult load(String method, int requests, int threads, int stock, Runnable buy) {
        synchronized (RUNNING) {
            String title = method + " · 재고 " + stock + ", 요청 " + requests + "건, 스레드 " + threads + "개";
            timeline.start(title);
            LoadStats stats = fire(method, requests, threads, stock, buy);
            return finish("load", title, new Outcome(stats, ""));
        }
    }

    /** 화면 "1개 사기". 되돌리지 않고 지금 상태에서 한 번 삽니다. 서버 두 대 실험에서도 이 길로 들어옵니다. */
    public String buyOnce(Runnable buy) {
        String result = new Tally(this::isSoldOut).attempt(buy);
        timeline.log("→ " + result);
        return result;
    }

    // ---------------------------------------------------------------- 시나리오 쪽 도우미

    protected void add(String id, String group, String title, String question, Supplier<Outcome> body) {
        scenarios.put(id, new Scenario(new Info(id, group, title, question), body));
    }

    protected void prepare(int stock) {
        gate.clear();
        database.reset(ID, stock);
        resetFeature(stock);
    }

    /**
     * 재고 stock 으로 되돌리고 요청 requests 건을 스레드 threads 개로 한꺼번에 보냅니다.
     * 스레드 이름은 구매01, 구매02 ... 이고 주문 행의 buyer 에 남습니다.
     */
    protected LoadStats fire(String method, int requests, int threads, int stock, Runnable buy) {
        prepare(stock);
        return shoot(method, requests, threads, stock, buy);
    }

    /** fire 와 같은데 처음 상태로 되돌리지 않습니다. 되돌린 뒤 무언가를 망가뜨려 놓고 보낼 때 씁니다. */
    protected LoadStats shoot(String method, int requests, int threads, int stock, Runnable buy) {
        Tally tally = new Tally(this::isSoldOut);
        AtomicInteger names = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads,
                r -> new Thread(r, String.format("구매%02d", names.incrementAndGet())));
        CountDownLatch go = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(requests);
        for (int i = 0; i < requests; i++) {
            boolean verbose = i < VERBOSE_REQUESTS;
            pool.submit(() -> {
                Timeline.mute(!verbose);
                try {
                    await(go);
                    tally.attempt(buy);
                } finally {
                    Timeline.mute(false);
                    done.countDown();
                }
            });
        }
        timeline.log("재고 " + stock + "개에 요청 " + requests + "건을 스레드 " + threads + "개로 동시에 보냄. 처음 "
                + VERBOSE_REQUESTS + "건만 적고 나머지는 숨김");
        long begin = System.currentTimeMillis();
        go.countDown();
        await(done);
        long elapsed = System.currentTimeMillis() - begin;
        pool.shutdown();
        timeline.log("모두 끝남");
        return measure(method, stock, requests, threads, elapsed, tally);
    }

    /** 두세 명 재현에서 씁니다. 스레드를 직접 띄우고 다 끝난 뒤 measure 로 숫자를 냅니다. */
    protected Thread buyer(Tally tally, String name, Runnable buy) {
        return start(name, () -> timeline.log("→ " + tally.attempt(buy)));
    }

    protected Tally tally() {
        return new Tally(this::isSoldOut);
    }

    protected LoadStats measure(String method, int stock, int requests, int threads, long elapsedMs, Tally tally) {
        return new LoadStats(method, stock, requests, threads, elapsedMs, tally.success(), tally.soldOut(),
                tally.errors(), database.orders(ID), database.stock(ID), extra());
    }

    /** 모든 상태 표에 공통으로 들어가는 DB 줄로 시작하는 표를 만듭니다. */
    protected Map<String, Object> baseSnapshot() {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("DB 재고 (product.stock)", database.stock(ID));
        state.put("DB 버전 (product.version)", database.version(ID));
        state.put("주문 행 수 (purchase_order)", database.orders(ID));
        state.put("마지막 구매자", String.join(", ", database.lastBuyers(ID, 5)));
        return state;
    }

    private ScenarioResult finish(String id, String title, Outcome outcome) {
        LoadStats stats = outcome.stats();
        Kind kind = stats.kind();
        String verdict = (stats.reason() + " " + outcome.verdict()).trim();
        timeline.note("");
        timeline.note(stats.summary());
        timeline.note("[" + kind.label() + "] " + verdict);
        board.add(feature(), title, stats);
        return new ScenarioResult(id, title, kind, kind.label(), verdict, stats, timeline.lines(), snapshot());
    }

    protected static Thread start(String name, Runnable body) {
        Thread thread = new Thread(body, name);
        thread.start();
        return thread;
    }

    protected static void joinAll(Thread... threads) {
        for (Thread thread : threads) {
            try {
                thread.join(30_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    protected static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    protected static void waitUntil(Supplier<Boolean> condition, long timeoutMs) {
        long until = System.currentTimeMillis() + timeoutMs;
        while (!condition.get() && System.currentTimeMillis() < until) {
            sleep(5);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.MINUTES)) {
                throw new IllegalStateException("5분 넘게 안 끝났습니다");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 시나리오 묶음이 받는 연습장 장치 묶음. 생성자 인자를 줄이려고 묶었습니다. */
    public record Lab(LabDatabase database, Gate gate, Timeline timeline, ResultBoard board) {
    }
}
