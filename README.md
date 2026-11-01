# 상품 검색 구현 학습

기존 쇼핑 프로젝트를 참고해 한국어 상품 검색을 직접 구현하고 검증하는 프로젝트.
기존 프로젝트에서 수행했던 역할과 이 프로젝트에서 새로 구현한 작업은 구분한다.

## 구현 범위

- 상품 데이터를 DB에 저장하고 조회
- DB 검색 API
- Elasticsearch 매핑·한국어 분석기와 상품 색인
- Elasticsearch 검색 API와 카테고리 필터
- 같은 데이터로 DB·ES 검색 속도와 결과 비교

## 진행 순서와 커밋 단위

- [x] 저장소와 작업 범위 정리
- [x] Spring Boot 프로젝트 구성·실행 확인
- [x] 상품 모델과 DB 연결
- [x] 한국어 상품 초기 데이터 준비
- [x] DB 검색 API
- [ ] ES 매핑·분석기와 배치 색인
- [ ] ES 검색·필터·응답 구현
- [ ] 비교 실험과 결과·한계 정리

코드는 파일별로 목적을 설명한 뒤 작성하고, 검증한 작업 단위별로 커밋한다.

## 환경

현재 Java 17, Spring Boot 3.4.5, Gradle 8.13을 사용한다.
PostgreSQL에 JPA로 연결하며 기존 로컬 실습 DB 컨테이너를 사용한다.
Elasticsearch·Nori 연동은 이후 구현 단계에서 추가한다.

| DB 설정 | 기본값 |
| --- | --- |
| 주소 | jdbc:postgresql://localhost:15432/peek_pick_db |
| 사용자 | ppdbuser |
| 비밀번호 | local_db_password (로컬 학습용) |
| 테이블 | study_product |

DB_URL, DB_USERNAME, DB_PASSWORD 환경변수로 접속 설정을 변경할 수 있다.
Product 엔티티는 한국어 상품명·설명·카테고리·삭제 여부를 저장한다.
로컬 학습에서는 ddl-auto=update로 테이블을 준비한다.
기존 tbl_product_* 테이블은 초기 데이터 복사 때만 읽으며 수정하지 않는다.

## 실행

IntelliJ에서 이 폴더를 Gradle 프로젝트로 열고 Project SDK·Gradle JVM을 Java 17로 선택한다.
`SearchStudyApplication`의 main 메서드를 실행하면 localhost:18080에 웹 서버가 시작된다.

터미널에서는 JAVA_HOME이 Java 17을 가리키도록 설정한 뒤 다음을 실행한다.

```powershell
.\gradlew.bat bootRun
```

빌드:

```powershell
.\gradlew.bat bootJar
```

실행 전 로컬 PostgreSQL 컨테이너를 켜야 한다.
현재 DB 검색 API를 제공한다. Elasticsearch 검색은 이후 추가한다.
브라우저로 루트 주소에 접속하면 404가 나오는 것이 정상이다.

## DB 검색 API

```text
GET /api/products/search/db?keyword=주스&category=음료&page=0&size=12
```

| 입력 | 조건 |
| --- | --- |
| keyword | 필수, 공백 제거 후 1~200자 |
| category | 선택, 정확한 카테고리 값. 빈 값이면 필터 없음 |
| page | 기본 0, 0 이상 |
| size | 기본 12, 1~100 |

상품명 또는 설명을 대소문자 구분 없이 LIKE 부분 검색한다.
입력의 %, _, !는 와일드카드가 아닌 일반 문자로 처리하고 삭제 상품은 제외한다.
상품 ID 오름차순이며, 관련도 정렬은 아직 없다.
응답은 items, page, size, hasNext다. Slice로 다음 페이지 여부만 판단하고 전체 개수는 세지 않는다.

코드 흐름:

```text
ProductSearchController → ProductSearchService → ProductRepository → PostgreSQL
```

## 통합 검사

실행 중인 로컬 PostgreSQL이 필요하다. 검사 상품은 각 테스트 후 롤백한다.

```powershell
.\gradlew.bat integrationTest
```

Controller부터 실제 DB까지 MockMvc로 검사한다. 모킹한 DB가 아니며 실제 TCP 서버 접속은 별도 확인한다.
검색·카테고리·삭제 제외, 페이징, 입력 검증, LIKE 특수문자, 영문 대소문자 처리를 확인한다.
기본 test 작업에서는 로컬 DB가 필요한 통합 검사를 제외한다.

## 한국어 상품 초기 데이터 적재

로컬 DB에 기존 `tbl_product_base`, `tbl_product_ko` 데이터가 있어야 한다.
웹 서버를 종료한 상태에서 다음 명령으로 실행한다.

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=seed --spring.main.web-application-type=none"
```

`ProductSeedRunner`가 기존 공통·한국어 상품을 ID로 연결해 `study_product`에 복사한다.
같은 ID는 건너뛰므로 반복 실행해도 중복되지 않고, 기존 상품을 덮어쓰지 않는다.
이후 자동 생성 ID는 저장된 최대 상품 ID 다음부터 시작하도록 맞춘다.
일반 실행에서는 seed 프로필을 켜지 않으므로 복사 작업을 수행하지 않는다.
