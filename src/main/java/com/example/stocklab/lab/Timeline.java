package com.example.stocklab.lab;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 무엇이 어떤 순서로 일어났는지 적는 기록장. 화면 오른쪽 "타임라인"에 그대로 보입니다.
 * 줄마다 시작부터 몇 ms 지났는지와 누가(스레드) 했는지를 붙입니다.
 *
 * <p>요청 1,000건을 보낼 때 다 적으면 읽을 수가 없어서, 부하 실행은 처음 몇 건만 적고 나머지 스레드는
 * {@link #mute()} 로 조용히 시킵니다.
 */
@Component
public class Timeline {

    private static final int MAX = 400;
    private static final ThreadLocal<Boolean> MUTED = ThreadLocal.withInitial(() -> false);

    private final List<String> lines = new ArrayList<>();
    private long startedAt = System.currentTimeMillis();

    public synchronized void start(String title) {
        lines.clear();
        startedAt = System.currentTimeMillis();
        lines.add("=== " + title + " ===");
    }

    public void log(String message) {
        if (MUTED.get()) {
            return;
        }
        synchronized (this) {
            long elapsed = System.currentTimeMillis() - startedAt;
            lines.add(String.format("%6dms  [%s] %s", elapsed, who(), message));
            if (lines.size() > MAX) {
                lines.remove(1);
            }
        }
    }

    public synchronized void note(String message) {
        lines.add("          " + message);
    }

    public synchronized List<String> lines() {
        return List.copyOf(lines);
    }

    /** 지금 스레드가 남기는 줄을 버립니다. 부하 실행에서 씁니다. */
    public static void mute(boolean muted) {
        MUTED.set(muted);
    }

    private static String who() {
        String name = Thread.currentThread().getName();
        return name.startsWith("http-nio") ? "요청" : name;
    }
}
