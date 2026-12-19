package com.example.stocklab.lab;

import static org.assertj.core.api.Assertions.assertThat;

/** 시나리오 테스트가 같이 쓰는 확인. 기대값 NOT_MISMATCH 는 돌릴 때마다 맞음과 손해 사이를 오가는 경우입니다. */
public final class ScenarioAssert {

    private ScenarioAssert() {
    }

    public static void check(ScenarioResult result, String expected) {
        result.timeline().forEach(System.out::println);
        if ("NOT_MISMATCH".equals(expected)) {
            assertThat(result.kind()).as(result.verdict()).isNotEqualTo(Kind.MISMATCH);
        } else {
            assertThat(result.kind()).as(result.verdict()).isEqualTo(Kind.valueOf(expected));
        }
    }
}
