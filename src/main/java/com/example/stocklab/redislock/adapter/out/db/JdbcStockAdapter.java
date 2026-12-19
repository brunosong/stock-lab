package com.example.stocklab.redislock.adapter.out.db;

import com.example.stocklab.lab.Timeline;
import com.example.stocklab.redislock.application.port.out.StockDbPort;
import com.example.stocklab.redislock.domain.Product;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** MySQL 에 보내는 SQL. 무슨 SQL 이 나가는지 타임라인에 그대로 적습니다. */
@Component
public class JdbcStockAdapter implements StockDbPort {

    private final JdbcTemplate jdbc;
    private final Timeline timeline;

    public JdbcStockAdapter(JdbcTemplate jdbc, Timeline timeline) {
        this.jdbc = jdbc;
        this.timeline = timeline;
    }

    @Override
    public Product find(long productId) {
        Product product = jdbc.queryForObject("SELECT id, stock FROM product WHERE id = ?",
                (rs, i) -> new Product(rs.getLong("id"), rs.getInt("stock")), productId);
        timeline.log("SELECT stock → " + product.stock());
        return product;
    }

    @Override
    public void updateStock(Product product) {
        timeline.log("UPDATE product SET stock = " + product.stock());
        jdbc.update("UPDATE product SET stock = ? WHERE id = ?", product.stock(), product.id());
    }

    @Override
    public void insertOrder(long productId) {
        jdbc.update("INSERT INTO purchase_order (product_id, buyer) VALUES (?, ?)",
                productId, Thread.currentThread().getName());
        timeline.log("INSERT 주문");
    }
}
