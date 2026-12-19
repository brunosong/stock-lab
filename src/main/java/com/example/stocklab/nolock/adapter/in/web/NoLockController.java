package com.example.stocklab.nolock.adapter.in.web;

import com.example.stocklab.lab.ScenarioBook;
import com.example.stocklab.lab.ScenarioResult;
import com.example.stocklab.lab.Timeline;
import com.example.stocklab.nolock.adapter.in.scenario.NoLockScenarios;
import com.example.stocklab.nolock.application.port.in.BuyUseCase;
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

/** 화면 /nolock/index.html 이 부르는 API. HTTP 요청을 유스케이스 호출로 바꿉니다. */
@RestController
@RequestMapping("/api/nolock")
public class NoLockController {

    private final NoLockScenarios scenarios;
    private final BuyUseCase buy;
    private final Timeline timeline;

    public NoLockController(NoLockScenarios scenarios, BuyUseCase buy, Timeline timeline) {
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
    public Map<String, Object> buy(@RequestParam(defaultValue = "nolock") String how) {
        String result = scenarios.buyOnce(() -> buy.buy(ID));
        return Map.of("result", result, "state", scenarios.snapshot(), "timeline", timeline.lines());
    }

    @PostMapping("/load")
    public ScenarioResult load(@RequestParam(defaultValue = "nolock") String how,
                               @RequestParam(defaultValue = "1000") int requests,
                               @RequestParam(defaultValue = "10") int threads,
                               @RequestParam(defaultValue = "100") int stock) {
        return scenarios.load("락 없음", requests, threads, stock, () -> buy.buy(ID));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> error(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("error", String.valueOf(e.getMessage())));
    }
}
