package com.example.stocklab.lab;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 경쟁 상황을 매번 똑같이 재현하려고 넣은 멈춤 지점.
 *
 * <p>실제로는 두 요청이 어떤 순서로 겹칠지 운에 달려 있습니다. 연습장에서는 시나리오가 특정 스레드를
 * 특정 지점에서 세워 두었다가 원하는 순서로 풀어 줘서, "가끔" 생기는 일을 항상 일어나게 합니다.
 * 걸어 둔 지점은 한 번만 멈춥니다(낙관적 락 재시도처럼 같은 지점을 두 번 지나도 두 번째는 그냥 지나감).
 * 걸어 두지 않은 지점과 화면에서 직접 누를 때는 아무 영향이 없습니다.
 */
@Component
public class Gate {

    private record Hold(CountDownLatch arrived, CountDownLatch release, AtomicBoolean used) {
    }

    private final Map<String, Hold> holds = new ConcurrentHashMap<>();
    private final Timeline timeline;

    public Gate(Timeline timeline) {
        this.timeline = timeline;
    }

    /** thread 라는 이름의 스레드가 point 에 오면 세워 두라고 걸어 둡니다. */
    public void arm(String point, String thread) {
        holds.put(key(point, thread), new Hold(new CountDownLatch(1), new CountDownLatch(1), new AtomicBoolean()));
    }

    /** 서비스 코드 안에서 부릅니다. 걸려 있지 않으면 바로 지나갑니다. */
    public void pass(String point) {
        Hold hold = holds.get(key(point, Thread.currentThread().getName()));
        if (hold == null || !hold.used().compareAndSet(false, true)) {
            return;
        }
        timeline.log("(멈춤) " + point);
        hold.arrived().countDown();
        await(hold.release());
        timeline.log("(다시 출발) " + point);
    }

    /** 그 스레드가 멈춤 지점에 도착할 때까지 기다립니다. */
    public void awaitArrival(String point, String thread) {
        await(holds.get(key(point, thread)).arrived());
    }

    public void release(String point, String thread) {
        holds.get(key(point, thread)).release().countDown();
    }

    public void clear() {
        holds.values().forEach(h -> h.release().countDown());
        holds.clear();
    }

    private static String key(String point, String thread) {
        return point + "@" + thread;
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException("멈춤 지점에서 15초 넘게 기다렸습니다");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
