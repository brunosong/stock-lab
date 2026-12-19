package com.example.stocklab.nolock.application;

import com.example.stocklab.lab.Gate;
import com.example.stocklab.lab.TxTrace;
import com.example.stocklab.nolock.application.port.in.BuyUseCase;
import com.example.stocklab.nolock.application.port.out.StockDbPort;
import com.example.stocklab.nolock.domain.Product;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 아무것도 안 한 버전. 읽고, 앱에서 하나 빼고, 그 숫자를 저장합니다.
 *
 * <p>두 요청이 같은 재고(예: 57)를 읽으면 둘 다 56 을 저장합니다. 주문은 둘 다 들어갔는데 재고는
 * 하나만 줄었습니다. 이게 갱신 손실입니다.
 */
@Service
public class NoLockBuyService implements BuyUseCase {

    /** 연습장 멈춤 지점. 재고를 읽은 바로 뒤. */
    public static final String AFTER_READ = "재고 읽은 뒤";

    private final StockDbPort db;
    private final Gate gate;
    private final TxTrace tx;

    public NoLockBuyService(StockDbPort db, Gate gate, TxTrace tx) {
        this.db = db;
        this.gate = gate;
        this.tx = tx;
    }

    @Override
    @Transactional
    public void buy(long productId) {
        tx.trace();
        Product product = db.find(productId);
        gate.pass(AFTER_READ);
        db.updateStock(product.decreased());
        db.insertOrder(productId);
    }
}
