package com.example.stocklab.jvm.domain;

/**
 * 서버 두 대. 연습장에서는 한 JVM 안에 객체 두 개로 흉내 냅니다.
 * synchronized 는 객체(모니터)마다 따로라서, 객체가 둘이면 JVM 이 둘인 것과 같은 상황이 됩니다.
 */
public enum Server {
    A("서버A"), B("서버B");

    private final String label;

    Server(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
