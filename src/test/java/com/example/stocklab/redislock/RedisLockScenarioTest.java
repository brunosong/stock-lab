package com.example.stocklab.redislock;

import com.example.stocklab.redislock.adapter.in.scenario.RedisLockScenarios;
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
class RedisLockScenarioTest {

    @Autowired
    RedisLockScenarios scenarios;

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "redisson-race, OK",
            "redisson-lease, MISMATCH",
            "redisson-unlock, MISMATCH",
            "spin-race, OK",
            "spin-del, MISMATCH",
            "spin-lua, MISMATCH",
            "redisson-load, OK",
            "redisson-load-wait, UNSOLD",
            "spin-load, OK",
    })
    void scenario(String id, String expected) {
        ScenarioAssert.check(scenarios.run(id), expected);
    }
}
