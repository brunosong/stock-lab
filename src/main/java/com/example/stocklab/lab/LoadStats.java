package com.example.stocklab.lab;

import java.util.Map;

/**
 * 한 번 돌린 결과의 숫자. README 결과 표 한 줄과 같은 모양입니다.
 *
 * @param initialStock 처음 재고
 * @param success      성공 응답 수(예외 없이 끝난 요청)
 * @param soldOut      품절 응답 수
 * @param errors       그 밖의 실패. 예외 이름별 건수
 * @param orders       끝난 뒤 DB 에 있는 주문 행 수
 * @param stockLeft    끝난 뒤 DB 재고
 * @param extra        기능마다 더 보는 숫자(SET 보낸 횟수, Redis 에 남은 숫자 등)
 */
public record LoadStats(String method, int initialStock, int requests, int threads, long elapsedMs,
                        int success, int soldOut, Map<String, Integer> errors, long orders, int stockLeft,
                        Map<String, Object> extra) {

    public int failed() {
        return errors.values().stream().mapToInt(Integer::intValue).sum();
    }

    public Kind kind() {
        if (stockLeft < 0 || orders != initialStock - stockLeft || success != orders) {
            return Kind.MISMATCH;
        }
        if ((stockLeft > 0 && soldOut + failed() > 0) || failed() > 0) {
            return Kind.UNSOLD;
        }
        return Kind.OK;
    }

    /** 왜 그 판정인지 한 문장. */
    public String reason() {
        return switch (kind()) {
            case MISMATCH -> orders != initialStock - stockLeft
                    ? "주문은 " + orders + "건인데 재고는 " + (initialStock - stockLeft) + "개만 줄었습니다."
                    : "성공 응답은 " + success + "건인데 주문 행은 " + orders + "건입니다.";
            case UNSOLD -> stockLeft > 0
                    ? "재고가 " + stockLeft + "개 남았는데 품절이나 실패를 받은 사람이 " + (soldOut + failed()) + "명 있습니다."
                    : "다 팔리긴 했지만, 재고 때문이 아닌 실패로 못 산 사람이 " + failed() + "명 있습니다. 먼저 온 사람이 실패하고 늦게 온 사람이 샀을 수 있습니다.";
            case OK -> "주문 " + orders + "건, 재고도 " + orders + "개 줄었습니다.";
        };
    }

    public String summary() {
        return String.format("%,dms · 성공 %d · 품절 %d · 그 밖의 실패 %s · 주문 %d건 · 남은 재고 %d",
                elapsedMs, success, soldOut, errors.isEmpty() ? "0" : errors.toString(), orders, stockLeft);
    }
}
