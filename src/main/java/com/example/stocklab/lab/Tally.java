package com.example.stocklab.lab;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/** 요청마다 성공, 품절, 그 밖의 실패를 셉니다. 여러 스레드가 같이 씁니다. */
public class Tally {

    private final Predicate<Throwable> isSoldOut;
    private final AtomicInteger success = new AtomicInteger();
    private final AtomicInteger soldOut = new AtomicInteger();
    private final Map<String, Integer> errors = new ConcurrentHashMap<>();

    public Tally(Predicate<Throwable> isSoldOut) {
        this.isSoldOut = isSoldOut;
    }

    /** 사기 한 번. 결과를 세고 "성공", "품절", "실패: 예외이름" 중 하나를 돌려줍니다. */
    public String attempt(Runnable buy) {
        try {
            buy.run();
            success.incrementAndGet();
            return "성공";
        } catch (RuntimeException e) {
            if (isSoldOut.test(e)) {
                soldOut.incrementAndGet();
                return "품절";
            }
            errors.merge(e.getClass().getSimpleName(), 1, Integer::sum);
            return "실패: " + e.getClass().getSimpleName() + " " + e.getMessage();
        }
    }

    public int success() {
        return success.get();
    }

    public int soldOut() {
        return soldOut.get();
    }

    public Map<String, Integer> errors() {
        return new TreeMap<>(errors);
    }
}
