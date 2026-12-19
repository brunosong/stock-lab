# 선착순 재고 차감 연습장 (stock-lab)

## 본 것

1.
2.
3.

---

## 1. 실행

```
cd D:\STUDY\stock-lab
docker compose up -d
mvnw spring-boot:run
```

MySQL은 3316 포트입니다. 3306은 brunosong-mysql이 쓰고 있어서 뺐습니다. 앱은 8101 포트입니다.

할 순서는 위키 `경력기술서/면접 준비/실습 4 선착순 재고 차감 순서.md`에 있습니다.

---

## 2. 지금 있는 것

화면(타임리프):

| 주소 | 화면 |
|---|---|
| `/shop` | 구매자 상품 목록. 남은 수량, 마감 임박, 품절 표시 |
| `/shop/products/{id}` | 상품 상세와 구매하기 버튼 |
| `/admin/products` | 판매자. 상품 등록, 이름과 재고 바꾸기, 삭제 |

구매하기 버튼은 아직 아무 차감도 안 합니다. `web/ShopController.buy`에 실습에서 만든 차감 서비스를 연결합니다.

상품 CRUD API:

| 요청 | 하는 일 |
|---|---|
| `POST /products` | 상품 만들기. 본문 `{"name":"limited","stock":100}` |
| `GET /products/{id}` | 하나 조회. 없으면 404 |
| `GET /products` | 목록 |
| `PUT /products/{id}` | 이름과 재고 바꾸기 |
| `DELETE /products/{id}` | 삭제 |

---

## 3. 결과

| 방식 | 걸린 시간(ms) | 성공 | 품절 | 그 밖의 실패 | 주문 행 수 | 남은 재고 |
|---|---|---|---|---|---|---|
