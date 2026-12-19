package com.example.stocklab.dblock.adapter.out.db;

import com.example.stocklab.dblock.application.port.out.StockDbPort;
import com.example.stocklab.dblock.domain.Product;
import com.example.stocklab.lab.Timeline;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

/**
 * MySQL 에 보내는 SQL. JPA 로 짜면 이렇게 바뀝니다(basic 패키지).
 * <ul>
 *   <li>findForUpdate = {@code @Lock(LockModeType.PESSIMISTIC_WRITE)}</li>
 *   <li>updateStockIfVersion = 엔티티의 {@code @Version}. JPA 가 UPDATE 에 version 조건을 붙여 줌</li>
 *   <li>decreaseIfInStock = {@code @Modifying @Query("update ... where p.stock > 0")}</li>
 * </ul>
 */
@Component
public class JdbcStockAdapter implements StockDbPort {

    private static final RowMapper<Product> MAPPER =
            (rs, i) -> new Product(rs.getLong("id"), rs.getInt("stock"), rs.getLong("version"));

    private final JdbcTemplate jdbc;
    private final Timeline timeline;

    public JdbcStockAdapter(JdbcTemplate jdbc, Timeline timeline) {
        this.jdbc = jdbc;
        this.timeline = timeline;
    }

    @Override
    public Product find(long productId) {
        Product product = jdbc.queryForObject("SELECT id, stock, version FROM product WHERE id = ?", MAPPER, productId);
        timeline.log("SELECT → 재고 " + product.stock() + ", 버전 " + product.version());
        return product;
    }

    @Override
    public Product findForUpdate(long productId) {
        timeline.log("SELECT ... FOR UPDATE 보냄");
        Product product = jdbc.queryForObject("SELECT id, stock, version FROM product WHERE id = ? FOR UPDATE",
                MAPPER, productId);
        timeline.log("행 락 잡음 → 재고 " + product.stock());
        return product;
    }

    @Override
    public void updateStock(Product product) {
        timeline.log("UPDATE product SET stock = " + product.stock());
        jdbc.update("UPDATE product SET stock = ? WHERE id = ?", product.stock(), product.id());
    }

    @Override
    public int updateStockIfVersion(Product product) {
        int updated = jdbc.update("UPDATE product SET stock = ?, version = version + 1 WHERE id = ? AND version = ?",
                product.stock(), product.id(), product.version());
        timeline.log("UPDATE product SET stock = " + product.stock() + ", version = version + 1 WHERE version = "
                + product.version() + " → " + updated + "행");
        return updated;
    }

    @Override
    public int decreaseIfInStock(long productId) {
        timeline.log("UPDATE product SET stock = stock - 1 WHERE stock > 0 보냄");
        int updated = jdbc.update("UPDATE product SET stock = stock - 1 WHERE id = ? AND stock > 0", productId);
        timeline.log("→ " + updated + "행" + (updated == 0 ? " (stock > 0 에 걸림 = 품절)" : ""));
        return updated;
    }

    @Override
    public void insertOrder(long productId) {
        jdbc.update("INSERT INTO purchase_order (product_id, buyer) VALUES (?, ?)",
                productId, Thread.currentThread().getName());
        timeline.log("INSERT 주문");
    }
}
