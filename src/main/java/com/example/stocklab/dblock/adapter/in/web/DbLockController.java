package com.example.stocklab.dblock.adapter.in.web;

import com.example.stocklab.dblock.adapter.in.scenario.DbLockScenarios;
import com.example.stocklab.dblock.application.port.in.DbLockBuyUseCase;
import com.example.stocklab.lab.ScenarioBook;
import com.example.stocklab.lab.ScenarioResult;
import com.example.stocklab.lab.Timeline;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static com.example.stocklab.lab.ScenarioBook.ID;

/** 화면 /dblock/index.html 이 부르는 API. */
@RestController
@RequestMapping("/api/dblock")
public class DbLockController {

    private final DbLockScenarios scenarios;
    private final DbLockBuyUseCase buy;
    private final Timeline timeline;

    public DbLockController(DbLockScenarios scenarios, DbLockBuyUseCase buy, Timeline timeline) {
        this.scenarios = scenarios;
        this.buy = buy;
        this.timeline = timeline;
    }

    @GetMapping("/scenarios")
    public List<ScenarioBook.Info> list() {
        return scenarios.list();
    }

    @PostMapping("/scenarios/{id}")
    public ScenarioResult run(@PathVariable String id) {
        return scenarios.run(id);
    }

    @GetMapping("/state")
    public Map<String, Object> view() {
        return Map.of("state", scenarios.snapshot(), "timeline", timeline.lines());
    }

    @PostMapping("/reset")
    public Map<String, Object> reset(@RequestParam(defaultValue = "100") int stock) {
        scenarios.reset(stock);
        timeline.start("처음 상태로 되돌림 (재고 " + stock + ")");
        return view();
    }

    @PostMapping("/buy")
    public Map<String, Object> buy(@RequestParam String how, @RequestParam(defaultValue = "10") int maxAttempts) {
        String result = scenarios.buyOnce(action(how, maxAttempts));
        return Map.of("result", result, "state", scenarios.snapshot(), "timeline", timeline.lines());
    }

    @PostMapping("/load")
    public ScenarioResult load(@RequestParam String how,
                               @RequestParam(defaultValue = "10") int maxAttempts,
                               @RequestParam(defaultValue = "1000") int requests,
                               @RequestParam(defaultValue = "10") int threads,
                               @RequestParam(defaultValue = "100") int stock) {
        String label = switch (how) {
            case "pessimistic" -> "비관적 락";
            case "conditional" -> "조건부 UPDATE";
            default -> "낙관적 락 (" + maxAttempts + "번)";
        };
        return scenarios.load(label, requests, threads, stock, action(how, maxAttempts));
    }

    private Runnable action(String how, int maxAttempts) {
        return switch (how) {
            case "pessimistic" -> () -> buy.pessimistic(ID);
            case "conditional" -> () -> buy.conditional(ID);
            case "optimistic" -> () -> buy.optimistic(ID, maxAttempts);
            default -> throw new IllegalArgumentException("모르는 방식: " + how);
        };
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> error(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("error", String.valueOf(e.getMessage())));
    }
}
