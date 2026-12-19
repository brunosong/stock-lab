DROP TABLE IF EXISTS purchase_order;
DROP TABLE IF EXISTS product;

CREATE TABLE product (
    id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    name    VARCHAR(100) NOT NULL,
    stock   INT          NOT NULL,
    version BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE purchase_order (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT      NOT NULL,
    buyer      VARCHAR(50),
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    INDEX idx_purchase_order_product (product_id)
);

-- 연습장 화면은 모두 이 1번 상품을 씁니다. basic 테스트는 상품을 새로 만들어 씁니다.
INSERT INTO product (id, name, stock, version) VALUES (1, '한정판 운동화', 100, 0);
