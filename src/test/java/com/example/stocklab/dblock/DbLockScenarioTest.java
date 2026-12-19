package com.example.stocklab.dblock;

import com.example.stocklab.dblock.adapter.in.scenario.DbLockScenarios;
import com.example.stocklab.lab.ScenarioAssert;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 시나리오가 매번 같은 판정으로 끝나는지 확인합니다. docker compose up -d 로 MySQL, Redis 를 먼저 띄워야 합니다.
 * 테스트가 뜰 때 schema.sql 이 테이블을 다시 만드니, 앱을 띄워 둔 채로 돌리면 화면 쪽 데이터도 처음 상태가 됩니다.
 */
@SpringBootTest(properties = "server.port=0")
class DbLockScenarioTest {

    @Autowired
    DbLockScenarios scenarios;

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "pessimistic-race, OK",
            "conditional-race, OK",
            "optimistic-race, OK",
            "pessimistic-load, OK",
            "conditional-load, OK",
            "optimistic-load-1, UNSOLD",
            "optimistic-load-10, NOT_MISMATCH",
            "optimistic-load-100, NOT_MISMATCH",
    })
    void scenario(String id, String expected) {
        ScenarioAssert.check(scenarios.run(id), expected);
    }
}
