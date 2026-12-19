package com.example.stocklab.decr.domain;

/**
 * 어긋나게 만드는 장치. 모두 0 이면 정상 동작입니다.
 *
 * @param failEvery  DB 쓰기를 이 횟수마다 한 번 실패시킴. 0 이면 실패 없음
 * @param compensate DB 쓰기가 실패하면 INCR 로 Redis 숫자를 되돌릴지
 * @param crashEvery DECR 을 통과한 요청 중 이 수마다 한 명꼴로(DECR 결과 + 1 이 이 수의 배수일 때) 서버가 죽은 것처럼 멈춤.
 *                   되돌리기도 못 합니다. 0 이면 없음
 */
public record DecrOptions(int failEvery, boolean compensate, int crashEvery) {

    public static final DecrOptions NORMAL = new DecrOptions(0, true, 0);

    @Override
    public String toString() {
        if (failEvery == 0 && crashEvery == 0) {
            return "정상";
        }
        StringBuilder text = new StringBuilder();
        if (failEvery > 0) {
            text.append("DB 쓰기 ").append(failEvery).append("번에 1번 실패, ").append(compensate ? "INCR 로 되돌림" : "안 되돌림");
        }
        if (crashEvery > 0) {
            text.append(text.isEmpty() ? "" : ", ").append("DECR 뒤 ").append(crashEvery).append("번에 1번 서버 죽음");
        }
        return text.toString();
    }
}
