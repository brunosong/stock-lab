package com.example.stocklab.redislock.adapter.in.web;

import com.example.stocklab.lab.ScenarioBook;
import com.example.stocklab.lab.ScenarioResult;
import com.example.stocklab.lab.Timeline;
import com.example.stocklab.redislock.adapter.in.scenario.RedisLockScenarios;
import com.example.stocklab.redislock.application.port.in.RedisLockBuyUseCase;
import com.example.stocklab.redislock.domain.LockOptions;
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

/** 화면 /redislock/index.html 이 부르는 API. */
@RestController
@RequestMapping("/api/redislock")
public class RedisLockController {

    private final RedisLockScenarios scenarios;
    private final RedisLockBuyUseCase buy;
    private final Timeline timeline;

    public RedisLockController(RedisLockScenarios scenarios, RedisLockBuyUseCase buy, Timeline timeline) {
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
    public Map<String, Object> buy(@RequestParam String how,
                                   @RequestParam(defaultValue = "10000") long waitMs,
                                   @RequestParam(defaultValue = "3000") long leaseMs,
                                   @RequestParam(defaultValue = "0") long workMs,
                                   @RequestParam(defaultValue = "true") boolean safeUnlock) {
        String result = scenarios.buyOnce(action(how, new LockOptions(waitMs, leaseMs, workMs, safeUnlock)));
        return Map.of("result", result, "state", scenarios.snapshot(), "timeline", timeline.lines());
    }

    @PostMapping("/load")
    public ScenarioResult load(@RequestParam String how,
                               @RequestParam(defaultValue = "10000") long waitMs,
                               @RequestParam(defaultValue = "3000") long leaseMs,
                               @RequestParam(defaultValue = "0") long workMs,
                               @RequestParam(defaultValue = "true") boolean safeUnlock,
                               @RequestParam(defaultValue = "1000") int requests,
                               @RequestParam(defaultValue = "10") int threads,
                               @RequestParam(defaultValue = "100") int stock) {
        LockOptions options = new LockOptions(waitMs, leaseMs, workMs, safeUnlock);
        String label = ("redisson".equals(how) ? "Redisson" : "직접 짠 락") + " (" + options + ")";
        return scenarios.load(label, requests, threads, stock, action(how, options));
    }

    private Runnable action(String how, LockOptions options) {
        return switch (how) {
            case "redisson" -> () -> buy.withRedisson(ID, options);
            case "spin" -> () -> buy.withSpinLock(ID, options);
            default -> throw new IllegalArgumentException("모르는 방식: " + how);
        };
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> error(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("error", String.valueOf(e.getMessage())));
    }
}
