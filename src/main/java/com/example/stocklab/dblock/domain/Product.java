package com.example.stocklab.dblock.domain;

/**
 * 재고와 버전을 가진 상품. 버전은 낙관적 락에서 "내가 읽은 뒤로 누가 고쳤나"를 볼 때 씁니다.
 */
public record Product(long id, int stock, long version) {

    public Product decreased() {
        if (stock <= 0) {
            throw new SoldOutException(id);
        }
        return new Product(id, stock - 1, version);
    }
}
