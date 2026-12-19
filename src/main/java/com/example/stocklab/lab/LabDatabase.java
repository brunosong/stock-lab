package com.example.stocklab.lab;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 결과 확인과 화면 상태 표시용으로 DB 를 들여다보고, 처음 상태로 되돌립니다.
 * 재고를 빼는 코드는 각 기능의 DB 어댑터(adapter/out/db)에 있고, 여기에는 없습니다.
 */
@Component
public class LabDatabase {

    private final JdbcTemplate jdbc;

    public LabDatabase(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 1번 상품을 재고 stock 개, 버전 0 으로 되돌리고 주문을 비웁니다. */
    public void reset(long productId, int stock) {
        jdbc.update("DELETE FROM purchase_order WHERE product_id = ?", productId);
        jdbc.update("UPDATE product SET stock = ?, version = 0 WHERE id = ?", stock, productId);
    }

    public int stock(long productId) {
        return jdbc.queryForObject("SELECT stock FROM product WHERE id = ?", Integer.class, productId);
    }

    public long version(long productId) {
        return jdbc.queryForObject("SELECT version FROM product WHERE id = ?", Long.class, productId);
    }

    public long orders(long productId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM purchase_order WHERE product_id = ?", Long.class, productId);
    }

    /** 마지막 주문 몇 건의 구매자. 누가 샀는지 보려고. */
    public List<String> lastBuyers(long productId, int limit) {
        return jdbc.queryForList(
                "SELECT buyer FROM purchase_order WHERE product_id = ? ORDER BY id DESC LIMIT " + limit,
                String.class, productId);
    }

    public Map<String, Object> describe(long productId) {
        return Map.of("stock", stock(productId), "version", version(productId), "orders", orders(productId));
    }
}
