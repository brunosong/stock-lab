# 선착순 재고 차감 연습장 (stock-lab)

재고 100개짜리 상품 하나에 동시 요청을 보내고, 차감 방식을 바꿔 가며 몇 개가 팔리는지 봅니다. 방식마다 "두세 명이 어떤 순서로 겹치면 틀리는지"는 타임라인으로, "1,000명이 몰리면 숫자가 어떻게 되는지"는 결과 표로 확인합니다.

할 순서와 처음 연습한 기록은 위키 `경력기술서/면접 준비/실습 4 선착순 재고 차감 순서.md`에 있습니다. 이 프로젝트는 그 연습을 화면에서 다시 돌려 볼 수 있게 정리한 것입니다.

## 본 것

1.
2.
3.

---

## 0. 소스는 여기부터

| 파일 | 내용 |
|---|---|
| `basic/application/StockService.java` | 실무에서 JPA 로 짜는 모양 그대로. 조건부 UPDATE, 비관적 락(`@Lock`), 낙관적 락(`@Version` 과 재시도) |
| `test/.../basic/StockServiceTest.java` | 세 방식에 요청 1,000건을 보내 정확히 100개만 팔리는지 확인 |

`basic` 패키지에는 연습장 장치가 없습니다. 다른 기능 패키지(`nolock`, `jvm`, `dblock`, `redislock`, `decr`)는 경쟁 상황을 화면에서 재현하려고 멈춤 지점과 기록 코드가 섞여 있고, 어떤 SQL 이 나가는지 보이게 JPA 대신 SQL 을 직접 씁니다. `basic`을 먼저 이해한 뒤에 보세요. 폴더 구조는 6장에 있습니다.

```
mvnw test -Dtest=StockServiceTest
```

---

## 1. 실행

```
cd D:\STUDY\stock-lab
docker compose up -d
mvnw spring-boot:run
```

- 화면: http://localhost:8101
- 메인 화면에서 기능(락 없음, synchronized, DB 락, Redis 분산 락, Redis DECR)을 골라 들어갑니다. 아래쪽 "결과 표"에 모든 화면에서 돌린 결과가 모입니다.
- MySQL 은 3316 포트입니다. 3306은 `brunosong-mysql`이 쓰고 있어서 뺐습니다.
- Redis 는 6392 포트입니다. 6379는 `brunosong-redis`, 6390과 6391은 다른 연습장이 씁니다.
- 테이블은 띄울 때마다 `schema.sql`이 지우고 다시 만듭니다. 껐다 켜면 처음 상태입니다. 화면의 "처음부터" 버튼은 1번 상품의 재고와 주문만 되돌립니다.
- 테스트: `mvnw test` (기능마다 테스트 클래스 하나, 시나리오 31개 + basic 3개). MySQL 과 Redis 를 먼저 띄워야 합니다. 테스트도 뜰 때 테이블을 다시 만드니, 앱을 띄워 둔 채 돌리면 화면 쪽 데이터도 처음 상태가 됩니다. 기능 하나만 돌릴 때는 `mvnw test -Dtest=DbLockScenarioTest`처럼 고릅니다.

---

## 2. 화면 보는 법

- 왼쪽: 시나리오 목록. "재현"을 누르면 처음 상태로 되돌린 뒤 실행하고, 위에 판정과 설명이 뜹니다.
  - 두 명이 동시에: 멈춤 지점으로 스레드를 세워 두었다가 원하는 순서로 풀어서, 틀리는 순서를 매번 똑같이 만듭니다. 타임라인을 위에서 아래로 읽습니다.
  - 1,000명이 동시에: 재고 100 에 요청 1,000건을 스레드 10개로 보냅니다. 처음 3건만 타임라인에 적습니다.
- 판정은 세 가지입니다.

| 판정 | 색 | 뜻 |
|---|---|---|
| 맞음 | 초록 | 주문 행 수 = 줄어든 재고 = 성공 응답 수, 재고 때문이 아닌 실패 없음 |
| 어긋남 | 빨강 | 주문 행 수와 줄어든 재고가 다름(갱신 손실, 오버셀). 또는 성공 응답과 주문 행 수가 다름 |
| 손해 | 주황 | 숫자는 맞는데, 재고가 남은 채로 끝났거나 충돌, 락 대기 초과 같은 실패로 못 산 사람이 있음 |

- 현재 상태: 1번 상품의 DB 재고, 버전, 주문 행 수, 마지막 구매자, 그 기능이 쓰는 Redis 키(값과 남은 시간). 1초마다 새로 읽습니다.
- 직접 눌러 보기
  - 1개 사기: 되돌리지 않고 지금 상태에서 한 번 삽니다. 예: DB 락 화면에서 재고를 1로 "처음부터" → "조건부 UPDATE" 두 번 → 두 번째는 0행, 품절.
  - 동시에 보내기: 방식, 재고, 요청 수, 스레드 수를 골라 한꺼번에 보냅니다. Redis 분산 락 화면은 대기 시간, 쥐는 시간, 락 안 작업 시간, 풀기 방식을, DECR 화면은 DB 실패와 서버 죽음 흉내를 같이 고릅니다.
- 타임라인: 누가(스레드) 몇 ms에 무엇을 했는지. SQL 과 Redis 명령이 그대로 찍힙니다. `[구매A]`, `[구매01]`은 시나리오가 띄운 스레드, `[요청]`은 화면에서 누른 요청입니다.

---

## 3. 결과

화면 메인의 결과 표를 보고 옮겨 적습니다. 시간과 건수는 돌릴 때마다 달라집니다. 재고 100, 요청 1,000건, 스레드 10개 기준입니다.

| 방식 | 걸린 시간(ms) | 성공 | 품절 | 그 밖의 실패 | 주문 행 수 | 남은 재고 |
|---|---|---|---|---|---|---|

서버 두 대(6장 끝)

| 방식 | 결과별 건수 | 남은 재고 |
|---|---|---|

---

## 4. 시나리오 31개

### 1. 락 없음 (nolock)

| 시나리오 | 판정 | 한 줄 |
|---|---|---|
| 두 명이 같은 재고를 읽으면 | 어긋남 | 둘 다 10을 읽고 9를 저장. 주문 2건인데 재고는 1개만 줄어듦(갱신 손실) |
| 재고 100 에 1,000명 | 어긋남 | 1,000개가 다 팔리고 재고는 0. 재고만 보면 정상이라 주문 행 수로 세야 보임 |

### 2. synchronized (jvm)

| 시나리오 | 판정 | 한 줄 |
|---|---|---|
| synchronized 만 | 맞음 | 구매B 는 synchronized 앞에서 기다렸다가 9를 읽음. SQL 마다 자동 커밋이라 락이 풀릴 때 이미 커밋됨 |
| synchronized + @Transactional | 어긋남 | 메서드가 끝나 락이 풀린 뒤에 커밋됨. 그 틈에 구매B 가 커밋 전 옛 재고 10을 읽음 |
| 서버 두 대에서 synchronized | 어긋남 | 서버B 의 요청은 서버A 의 락을 모름 |
| 1,000명 세 가지 | 맞음 / 어긋남 / 어긋남 | 위와 같은 이유. 서버 두 대는 한 JVM 안의 객체 두 개로 흉내 냄 |

### 3. DB 락 세 가지 (dblock)

| 시나리오 | 판정 | 한 줄 |
|---|---|---|
| 비관적 락: FOR UPDATE | 맞음 | 구매B 의 SELECT 는 구매A 가 커밋할 때까지 DB 에서 답을 못 받음 |
| 조건부 UPDATE, 마지막 1개 | 맞음 | 구매B 의 UPDATE 는 기다렸다가 커밋된 최신 값(0)으로 `stock > 0`을 다시 봐서 0행, 품절 |
| 낙관적 락: 버전 충돌과 재시도 | 맞음 | 구매B 는 `WHERE version = 0`에 걸려 0행, 롤백 뒤 새로 읽어 다시 해서 성공 |
| 비관적 락, 조건부 UPDATE 1,000명 | 맞음 | 보통 조건부 UPDATE 가 더 짧음. 커넥션 풀을 늘려도 같은 행 하나를 기다리니 빨라지지 않음 |
| 낙관적 락 재시도 없음(@Version 만) | 손해 | 더 팔리지는 않지만 충돌로 실패한 사람이 많음 |
| 낙관적 락 10번, 100번 | 손해 또는 맞음 | 재시도를 늘리면 실패는 줄지만 그만큼 DB 를 더 두드림 |

### 4. Redis 분산 락 (redislock)

| 시나리오 | 판정 | 한 줄 |
|---|---|---|
| 락을 잡은 동안 다음 사람은 | 맞음 | Redisson 은 SET 을 두드리지 않고 풀렸다는 알림(pub/sub)을 기다림 |
| 쥐는 시간이 작업보다 짧으면 | 어긋남 | 쥐는 시간 300ms, 작업 800ms. 락이 작업 도중에 사라져 둘이 동시에 들어옴 |
| 같은 조건에서 그냥 unlock() | 어긋남 | 끝난 뒤 `IllegalMonitorStateException`. 사용자는 실패를 봤는데 주문은 들어감 |
| 못 잡으면 다시 SET | 맞음 | 직접 짠 락. 기다리는 동안 SET 을 수십 번 보냄 |
| 쥐는 시간이 짧고 그냥 DEL | 어긋남 | 구매A 가 끝나며 구매B 의 락을 지워 구매C 까지 들어옴. 겹침 2번, 재고 1개만 줄어듦 |
| 같은 조건에서 Lua 로 내 것만 DEL | 어긋남 | 구매C 는 기다림. 겹침 1번으로 줄지만, 쥐는 시간이 짧은 것 자체는 Lua 로 못 막음 |
| Redisson 기본값, 1,000명 | 맞음 | 맞지만 느림. 락을 잡은 요청은 품절이어도 하나씩 DB 에 감 |
| Redisson 대기 50ms, 1,000명 | 손해 | 대기 시간 안에 못 잡은 요청이 실패 |
| 직접 짠 락 기본값, 1,000명 | 맞음 | SET 을 요청 수보다 훨씬 많이 보냄(상태 표의 "SET 보낸 횟수") |

### 5. Redis DECR (decr)

| 시나리오 | 판정 | 한 줄 |
|---|---|---|
| DECR 로 앞에서 거르기 | 맞음 | 가장 빠름. DB 쓰기는 통과한 100건뿐. 끝난 뒤 Redis 숫자는 -900 |
| DB 쓰기 실패, 안 되돌림 | 손해 | Redis 는 품절인데 DB 에는 재고 10개가 남음 |
| DB 쓰기 실패, INCR 로 되돌림 | 손해 | 되돌린 숫자를 뒤에 온 요청이 가져가면 다 팔리고, 이미 숫자가 0 아래로 많이 내려간 뒤면 못 가져감 |
| DECR 직후 서버가 죽음 | 손해 | 죽은 서버는 되돌리기도 못 함. 2개가 안 팔림 |
| Redis 키가 사라지면 | 손해 | 키가 없으면 DECR 이 -1 을 줌. 재고 100개인데 모두 품절 |
| 사라진 키를 DB 재고로 다시 채우면 | 맞음 | DB 기준으로 다시 SET. 화면의 "Redis 를 DB 재고로 다시 채우기" 버튼과 같음 |

---

## 5. Redis 를 직접 들여다보기

다른 터미널에서 Redis 가 받는 명령을 실시간으로 볼 수 있습니다. 직접 짠 락의 SET 재시도가 줄줄이 찍힙니다.

```
docker exec -it stock-lab-redis-1 redis-cli MONITOR
```

```
docker exec -it stock-lab-redis-1 redis-cli
> GET stock:product:1          # DECR 숫자
> GET spinlock:product:1       # 직접 짠 락. 값이 잡은 쪽의 표지
> HGETALL lock:product:1       # Redisson 락. 해시, 필드가 "클라이언트ID:스레드ID", 값이 잡은 횟수
> PTTL lock:product:1          # 남은 쥐는 시간(ms)
```

---

## 6. 폴더 구조

redis-lab, upload-lab 과 같은 규칙입니다. 기능 하나가 패키지 하나이고, **한 기능을 보려면 그 패키지 하나만 열면 됩니다.** 기능끼리 코드가 겹쳐도 공통으로 빼지 않고 각자 가집니다(`domain/Product`, `adapter/out/db/JdbcStockAdapter`가 기능마다 따로 있음). 기능 안은 헥사고날 구조로 나눴습니다.

```
com.example.stocklab
├── StockLabApplication.java        빈 이름을 패키지까지 붙여 지음. 기능마다 같은 클래스 이름이 있어서
│
├── basic/                          실무 모양 그대로, JPA (연습장 장치 없음, 화면 없음, 테스트로 봄)
│   ├── domain/Product.java, PurchaseOrder.java     @Entity. Product 에 @Version
│   ├── repository/ProductRepository.java           @Lock(PESSIMISTIC_WRITE), @Modifying 조건부 UPDATE
│   └── application/StockService.java               세 방식. 고르는 기준을 주석에 적음
│
├── nolock/                         락 없음
│   ├── domain/Product.java, SoldOutException.java
│   ├── application/
│   │   ├── port/in/BuyUseCase.java
│   │   ├── port/out/StockDbPort.java               find, updateStock(stock = 숫자), insertOrder
│   │   └── NoLockBuyService.java
│   └── adapter/
│       ├── in/web/NoLockController.java            /api/nolock
│       ├── in/scenario/NoLockScenarios.java        화면처럼 유스케이스만 부름
│       └── out/db/JdbcStockAdapter.java
│
├── jvm/                            synchronized
│   ├── domain/Product.java, Server.java            서버A, 서버B
│   ├── application/
│   │   ├── port/in/SyncBuyUseCase.java             synchronized 만, 서버 골라서, + @Transactional
│   │   ├── SynchronizedBuyer.java                  서버 한 대 몫. 빈이 아니라 서버마다 new 로 하나씩
│   │   └── SyncBuyService.java                     @Transactional synchronized 메서드도 여기
│   └── adapter/ (web, scenario, out/db)
│
├── dblock/                         비관적 락, 조건부 UPDATE, 낙관적 락
│   ├── domain/Product.java                         재고와 버전
│   ├── application/
│   │   ├── port/in/DbLockBuyUseCase.java           pessimistic, conditional, optimistic(최대 시도)
│   │   ├── port/out/StockDbPort.java               findForUpdate, updateStockIfVersion, decreaseIfInStock
│   │   └── DbLockBuyService.java                   낙관적 락은 시도마다 TransactionTemplate 으로 새 트랜잭션
│   └── adapter/out/db/JdbcStockAdapter.java        FOR UPDATE, WHERE version = ?, WHERE stock > 0. JPA 로 바꾸면 무엇인지 주석
│
├── redislock/                      Redis 분산 락
│   ├── domain/LockOptions.java                     대기, 쥐는 시간, 락 안 작업, 풀기 방식
│   ├── application/
│   │   ├── port/out/LockPort.java                  tryLock, unlock. 어댑터 두 개
│   │   └── RedisLockBuyService.java                락 잡기 → 트랜잭션 → 커밋 → 락 풀기. 락 안에 몇 명 있는지 셈(연습장 장치)
│   └── adapter/out/redis/
│       ├── RedissonLockAdapter.java                RLock.tryLock, isHeldByCurrentThread
│       └── SpinLockAdapter.java                    SET NX PX, 재시도, Lua 로 내 것만 DEL. SET 횟수를 셈
│
├── decr/                           Redis DECR
│   ├── domain/DecrOptions.java                     DB 실패, 되돌리기, 서버 죽음 흉내
│   ├── application/
│   │   ├── port/out/StockCounterPort.java          set, decrement, increment
│   │   └── DecrBuyService.java                     DECR → 통과하면 DB(조건부 UPDATE) → 실패하면 INCR
│   └── adapter/out/redis/RedisStockCounterAdapter.java     stock:product:{id}
│
└── lab/                            연습장 장치. 기능이 아니라 기능을 재현하고 보여 주는 도구
    ├── ScenarioBook.java           기능별 시나리오 묶음의 바탕. 되돌리기, 두세 명 재현, 1,000명 부하(fire)
    ├── Gate.java                   경쟁 상황을 매번 같은 순서로 재현하려고 넣은 멈춤 지점
    ├── TxTrace.java                커밋, 롤백을 타임라인에 남기고 "커밋 직전" 멈춤 지점을 둠
    ├── Timeline.java               누가 몇 ms에 무엇을 했는지 기록. 부하 실행은 처음 3건만
    ├── Tally.java, LoadStats.java, Kind.java      성공, 품절, 실패 세기와 판정(맞음, 어긋남, 손해)
    ├── ResultBoard.java, LabController.java       메인 화면 결과 표 (/api/lab/results)
    ├── LabDatabase.java            결과 확인과 상태 표시용 DB 조회, 처음 상태로 되돌리기
    └── RedisPeek.java              상태 표시용 Redis 조회

resources/
├── schema.sql                띄울 때마다 product, purchase_order 를 다시 만들고 1번 상품을 넣음
└── static/
    ├── index.html            메인. 기능 고르기와 결과 표
    ├── lab.js, lab.css       기능 화면이 같이 쓰는 스크립트와 모양
    └── {nolock,jvm,dblock,redislock,decr}/index.html

test/.../{basic,nolock,jvm,dblock,redislock,decr}/   기능마다 테스트 클래스 하나
test/.../TwoServerLoad.java   진짜 서버 두 대에 요청 보내기 (아래)
```

의존 방향은 항상 바깥에서 안쪽입니다.

```
Controller, Scenarios(in 어댑터) → UseCase(in 포트) ← Service → out 포트 ← out 어댑터(MySQL, Redis, Redisson)
```

`lab`을 기능 패키지 밖에 공통으로 둔 이유: 모든 기능이 같은 1번 상품, 같은 DB, 같은 타임라인을 써야 화면에서 비교가 됩니다. 여기에는 재고를 빼는 코드가 하나도 없고, 재현과 관찰에 쓰는 도구만 있습니다. 기능 안 서비스가 `Gate`, `Timeline`, `TxTrace`를 부르는 줄은 연습장이라 넣은 것입니다(`basic`에는 없음).

연습장이라 실제와 다른 점이 있습니다.

- 경쟁 상황은 실제로는 "가끔" 일어납니다. 연습장은 `lab/Gate`로 스레드를 세워 두었다가 원하는 순서로 풀어서 항상 일어나게 했습니다.
- 화면의 서버A, 서버B 는 한 JVM 안의 객체 두 개입니다. synchronized 는 객체마다 따로라 같은 상황이 됩니다. 진짜 두 프로세스로 보려면 아래처럼 띄웁니다.
- "서버가 죽음", "DB 쓰기 실패"는 예외를 던져서 흉내 냅니다.

### 진짜 서버 두 대

터미널 두 개에서 띄웁니다. 두 번째 서버는 `spring.sql.init.mode=never`로 띄워서 첫 서버의 테이블을 지우지 않게 합니다.

```
mvnw spring-boot:run
mvnw spring-boot:run "-Dspring-boot.run.arguments=--server.port=8102 --spring.sql.init.mode=never"
```

그다음 IDE 에서 `TwoServerLoad`의 `main`을 실행합니다. 인자로 방식을 고릅니다: `sync`(기본), `sync-tx`, `dblock:conditional`, `dblock:pessimistic`, `redislock:redisson`, `redislock:spin`, `decr:decr`. 요청 1,000건을 8101, 8102 에 번갈아 보내고 결과별 건수와 상태를 찍습니다.

---

## 7. 면접에서 말할 것으로 연결

- 재고 차감은 "확인하고 빼는 일"을 한 덩어리로 만드는 문제입니다. 그 덩어리를 JVM 이 잡느냐(synchronized), DB 가 잡느냐(락, 조건부 UPDATE), Redis 가 잡느냐(분산 락, DECR)의 차이입니다.
- 락이 없으면 갱신 손실로 100개보다 많이 팔립니다. 재고 숫자만 보면 안 보이니 주문 행 수로 셉니다("재고 100 에 1,000명").
- synchronized 는 한 대에서만 맞고, @Transactional 과 같이 쓰면 락이 커밋보다 먼저 풀려 한 대에서도 틀립니다("synchronized + @Transactional").
- DB 안에서는 조건부 UPDATE 가 가장 가볍고, 읽은 값을 보고 앱에서 판단해야 하면 비관적 락입니다. 낙관적 락은 충돌이 잦은 선착순에는 실패와 재시도가 늘어 맞지 않습니다.
- 분산 락은 줄을 세울 뿐 DB 부하를 줄이지 않습니다. 락 잡기 → 트랜잭션 → 커밋 → 락 풀기 순서, 쥐는 시간은 작업보다 넉넉히(또는 와치독), 풀 때는 내 것만. 외부 결제 호출처럼 DB 락으로 못 막는 일을 서버 여러 대에서 한 번에 하나만 돌릴 때 씁니다.
- 트래픽이 크면 Redis DECR 로 앞에서 수량을 걸러 DB 에는 통과한 요청만 보냅니다. 대신 숫자가 두 군데라 DB 실패 시 되돌리기, 서버가 죽었을 때를 위한 대사, 키가 사라졌을 때 다시 채우기가 같이 있어야 합니다.
