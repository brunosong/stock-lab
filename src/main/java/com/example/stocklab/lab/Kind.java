package com.example.stocklab.lab;

/**
 * 끝났을 때 숫자가 맞는지. 화면 색깔(초록, 빨강, 주황)과 같습니다.
 */
public enum Kind {
    /** 주문 행 수 = 줄어든 재고 = 성공 응답 수, 팔 수 있는 만큼 다 팔림 */
    OK("맞음"),
    /** 주문 행 수와 줄어든 재고가 다름(갱신 손실, 오버셀). 또는 성공 응답과 주문 행 수가 다름 */
    MISMATCH("어긋남"),
    /**
     * 숫자는 맞는데 손해가 있음. 재고가 남은 채로 끝났거나(Redis 와 DB 차이),
     * 재고 때문이 아닌 실패(버전 충돌, 락 대기 초과)로 못 산 사람이 있음. 먼저 온 사람이 실패하고 늦게 온 사람이 샀을 수 있습니다.
     */
    UNSOLD("손해");

    private final String label;

    Kind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
