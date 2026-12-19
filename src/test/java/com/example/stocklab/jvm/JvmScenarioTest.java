package com.example.stocklab.jvm;

import com.example.stocklab.jvm.adapter.in.scenario.JvmScenarios;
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
class JvmScenarioTest {

    @Autowired
    JvmScenarios scenarios;

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "sync-race, OK",
            "tx-race, MISMATCH",
            "servers-race, MISMATCH",
            "sync-load, OK",
            "tx-load, MISMATCH",
            "servers-load, MISMATCH",
    })
    void scenario(String id, String expected) {
        ScenarioAssert.check(scenarios.run(id), expected);
    }
}
