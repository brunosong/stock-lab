package com.example.stocklab.dblock.application.port.out;

import com.example.stocklab.dblock.domain.Product;

public interface StockDbPort {

    Product find(long productId);

    Product findForUpdate(long productId);

    void updateStock(Product product);

    /** 버전이 읽을 때 그대로일 때만 저장하고 버전을 1 올립니다. 바뀐 행 수를 돌려줍니다(0 이면 누가 먼저 고침). */
    int updateStockIfVersion(Product product);

    /** 재고가 남았을 때만 하나 뺍니다. 바뀐 행 수를 돌려줍니다(0 이면 품절). */
    int decreaseIfInStock(long productId);

    void insertOrder(long productId);
}
