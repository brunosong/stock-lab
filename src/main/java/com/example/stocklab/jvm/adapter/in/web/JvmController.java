package com.example.stocklab.jvm.adapter.in.web;

import com.example.stocklab.jvm.adapter.in.scenario.JvmScenarios;
import com.example.stocklab.jvm.application.port.in.SyncBuyUseCase;
import com.example.stocklab.jvm.domain.Server;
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
import java.util.concurrent.atomic.AtomicInteger;

import static com.example.stocklab.lab.ScenarioBook.ID;

/**
 * 화면 /jvm/index.html 이 부르는 API.
 * POST /api/jvm/buy?how=sync 는 진짜 서버 두 대 실험(TwoServerLoad)에서도 씁니다.
 */
@RestController
@RequestMapping("/api/jvm")
public class JvmController {

    private final JvmScenarios scenarios;
    private final SyncBuyUseCase buy;
    private final Timeline timeline;

    public JvmController(JvmScenarios scenarios, SyncBuyUseCase buy, Timeline timeline) {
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
    public Map<String, Object> buy(@RequestParam String how) {
        String result = scenarios.buyOnce(action(how, new AtomicInteger()));
        return Map.of("result", result, "state", scenarios.snapshot(), "timeline", timeline.lines());
    }

    @PostMapping("/load")
    public ScenarioResult load(@RequestParam String how,
                               @RequestParam(defaultValue = "1000") int requests,
                               @RequestParam(defaultValue = "10") int threads,
                               @RequestParam(defaultValue = "100") int stock) {
        return scenarios.load(label(how), requests, threads, stock, action(how, new AtomicInteger()));
    }

    private Runnable action(String how, AtomicInteger turn) {
        return switch (how) {
            case "sync" -> () -> buy.buy(ID);
            case "sync-tx" -> () -> buy.buyInTransaction(ID);
            case "server-b" -> () -> buy.buyOn(Server.B, ID);
            case "servers" -> () -> buy.buyOn(turn.getAndIncrement() % 2 == 0 ? Server.A : Server.B, ID);
            default -> throw new IllegalArgumentException("모르는 방식: " + how);
        };
    }

    private static String label(String how) {
        return switch (how) {
            case "sync" -> "synchronized";
            case "sync-tx" -> "synchronized + @Transactional";
            case "server-b" -> "synchronized (서버B)";
            case "servers" -> "서버 두 대 synchronized";
            default -> how;
        };
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> error(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("error", String.valueOf(e.getMessage())));
    }
}
