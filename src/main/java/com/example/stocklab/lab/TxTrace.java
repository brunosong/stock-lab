package com.example.stocklab.lab;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 트랜잭션이 언제 커밋되고 롤백되는지 타임라인에 남깁니다. 연습장 장치입니다.
 *
 * <p>서비스가 트랜잭션 안에서 {@link #trace()} 를 부르면, 커밋 직전에 멈춤 지점 "커밋 직전"을 지나고,
 * 커밋이나 롤백이 끝나면 한 줄씩 남습니다. synchronized 와 @Transactional 을 같이 쓸 때
 * "락이 풀린 뒤에 커밋된다"를 눈으로 보려고 만들었습니다.
 */
@Component
public class TxTrace {

    public static final String BEFORE_COMMIT = "커밋 직전";

    private final Timeline timeline;
    private final Gate gate;

    public TxTrace(Timeline timeline, Gate gate) {
        this.timeline = timeline;
        this.gate = gate;
    }

    public void trace() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void beforeCommit(boolean readOnly) {
                gate.pass(BEFORE_COMMIT);
            }

            @Override
            public void afterCompletion(int status) {
                timeline.log(status == STATUS_COMMITTED ? "커밋" : "롤백");
            }
        });
    }
}
