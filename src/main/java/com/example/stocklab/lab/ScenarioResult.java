package com.example.stocklab.lab;

import java.util.List;
import java.util.Map;

/**
 * 시나리오나 부하 실행 한 번의 결과.
 *
 * @param kind    맞음, 어긋남, 손해
 * @param verdict 결과를 한두 문장으로 풀어 쓴 것
 */
public record ScenarioResult(String id, String title, Kind kind, String kindLabel, String verdict,
                             LoadStats stats, List<String> timeline, Map<String, Object> state) {
}
