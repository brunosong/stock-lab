package com.example.stocklab.lab;

import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 돌린 결과를 기능에 상관없이 모아 둡니다. 메인 화면의 "결과 표"이고, README 결과 표에 옮겨 적는 용도입니다.
 * 메모리에만 있어서 껐다 켜면 비워집니다.
 */
@Component
public class ResultBoard {

    public record Row(String at, String feature, String title, String kind, String reason, LoadStats stats) {
    }

    private static final int MAX = 200;
    private final List<Row> rows = new ArrayList<>();

    public synchronized void add(String feature, String title, LoadStats stats) {
        rows.add(new Row(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                feature, title, stats.kind().label(), stats.reason(), stats));
        if (rows.size() > MAX) {
            rows.remove(0);
        }
    }

    public synchronized List<Row> rows() {
        return List.copyOf(rows);
    }

    public synchronized void clear() {
        rows.clear();
    }
}
