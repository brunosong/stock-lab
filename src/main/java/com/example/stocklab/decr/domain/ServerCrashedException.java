package com.example.stocklab.decr.domain;

/** DECR 직후 서버가 죽은 것을 흉내 냅니다. 이 예외는 되돌리기 코드도 건너뜁니다(죽은 서버는 아무것도 못 하니까). */
public class ServerCrashedException extends RuntimeException {

    public ServerCrashedException() {
        super("DECR 직후 서버가 죽었다고 침");
    }
}
