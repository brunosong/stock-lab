package com.example.stocklab.decr.adapter.in.web;

import com.example.stocklab.decr.adapter.in.scenario.DecrScenarios;
import com.example.stocklab.decr.application.port.in.DecrBuyUseCase;
import com.example.stocklab.decr.domain.DecrOptions;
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

/** 화면 /decr/index.html 이 부르는 API. */
@RestController
@RequestMapping("/api/decr")
public class DecrController {

    private final DecrScenarios scenarios;
    private final DecrBuyUseCase buy;
    private final Timeline timeline;

    public DecrController(DecrScenarios scenarios, DecrBuyUseCase buy, Timeline timeline) {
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
        timeline.start("처음 상태로 되돌림 (재고 " + stock + ", Redis 도 " + stock + ")");
        return view();
    }

    @PostMapping("/buy")
    public Map<String, Object> buy(@RequestParam(defaultValue = "decr") String how,
                                   @RequestParam(defaultValue = "0") int failEvery,
                                   @RequestParam(defaultValue = "true") boolean compensate,
                                   @RequestParam(defaultValue = "0") int crashEvery) {
        String result = switch (how) {
            case "refill" -> {
                buy.refill(ID);
                yield "다시 채움";
            }
            case "decr" -> scenarios.buyOnce(() -> buy.buy(ID, new DecrOptions(failEvery, compensate, crashEvery)));
            default -> throw new IllegalArgumentException("모르는 방식: " + how);
        };
        return Map.of("result", result, "state", scenarios.snapshot(), "timeline", timeline.lines());
    }

    @PostMapping("/load")
    public ScenarioResult load(@RequestParam(defaultValue = "decr") String how,
                               @RequestParam(defaultValue = "0") int failEvery,
                               @RequestParam(defaultValue = "true") boolean compensate,
                               @RequestParam(defaultValue = "0") int crashEvery,
                               @RequestParam(defaultValue = "1000") int requests,
                               @RequestParam(defaultValue = "10") int threads,
                               @RequestParam(defaultValue = "100") int stock) {
        DecrOptions options = new DecrOptions(failEvery, compensate, crashEvery);
        return scenarios.load("Redis DECR (" + options + ")", requests, threads, stock, () -> buy.buy(ID, options));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> error(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("error", String.valueOf(e.getMessage())));
    }
}
