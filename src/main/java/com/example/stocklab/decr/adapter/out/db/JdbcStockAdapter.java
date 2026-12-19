package com.example.stocklab.decr.adapter.out.db;

import com.example.stocklab.decr.application.port.out.StockDbPort;
import com.example.stocklab.lab.Timeline;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** DB 는 조건부 UPDATE 로 씁니다. Redis 를 통과한 요청만 여기 옵니다. */
@Component
public class JdbcStockAdapter implements StockDbPort {

    private final JdbcTemplate jdbc;
    private final Timeline timeline;

    public JdbcStockAdapter(JdbcTemplate jdbc, Timeline timeline) {
        this.jdbc = jdbc;
        this.timeline = timeline;
    }

    @Override
    public int stock(long productId) {
        return jdbc.queryForObject("SELECT stock FROM product WHERE id = ?", Integer.class, productId);
    }

    @Override
    public int decreaseIfInStock(long productId) {
        int updated = jdbc.update("UPDATE product SET stock = stock - 1 WHERE id = ? AND stock > 0", productId);
        timeline.log("UPDATE product SET stock = stock - 1 WHERE stock > 0 → " + updated + "행");
        return updated;
    }

    @Override
    public void insertOrder(long productId) {
        jdbc.update("INSERT INTO purchase_order (product_id, buyer) VALUES (?, ?)",
                productId, Thread.currentThread().getName());
        timeline.log("INSERT 주문");
    }
}
