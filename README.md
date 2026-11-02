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
- [x] ES 연결·매핑·한국어 분석기
- [x] DB 상품 배치 색인
- [x] ES 검색·필터·응답 구현
- [x] 검색어별 품질 검토·로컬 HTTP 1차 비교와 한계 정리

코드는 파일별로 목적을 설명한 뒤 작성하고, 검증한 작업 단위별로 커밋한다.

## 코드 위치

```text
com.example.searchstudy
├─ SearchStudyApplication
├─ product
│  ├─ controller  ProductSearchController
│  ├─ service     ProductSearchService, ProductCommandService
│  ├─ event       ProductChangedEvent
│  ├─ repository  ProductRepository
│  ├─ entity      Product
│  ├─ dto         ProductSearchResponse
│  └─ runner      ProductSeedRunner
└─ search
   ├─ controller  ElasticsearchProductSearchController, ElasticsearchSearchErrorHandler
   ├─ document    ProductDocument
   ├─ service     ProductIndexService, ProductIndexRetryService, ElasticsearchProductSearchService
   ├─ listener    ProductIndexSyncListener
   └─ runner      ProductIndexRunner, ProductSyncRunner, SearchIndexInitializer
```

`product`는 DB 상품·검색, `search`는 Elasticsearch 문서·색인·검색을 담당한다.
테스트도 controller, document, service 위치에 맞춰 배치한다.

## 환경

현재 Java 17, Spring Boot 3.4.5, Gradle 8.13을 사용한다.
PostgreSQL에 JPA로 연결하며 기존 로컬 실습 DB 컨테이너를 사용한다.
Elasticsearch 8.15.5와 Nori를 사용한다. ES의 접속 설정은 다음 환경변수로 바꿀 수 있다.

| ES 설정 | 기본값 |
| --- | --- |
| ES_URI | http://localhost:19200 |
| ES_USERNAME | elastic |
| ES_PASSWORD | local_es_password (로컬 학습용) |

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

실행 전 로컬 PostgreSQL·Elasticsearch 컨테이너를 켜야 한다.
DB 검색과 Elasticsearch 검색 API를 제공한다.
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

## Elasticsearch 검색 API

```text
GET /api/products/search/es?keyword=주스&category=음료&page=0&size=12
```

keyword·category·size의 입력 제한은 DB 검색과 같다.
multi_match의 cross_fields + AND로 상품명·설명 전체에서 모든 검색 토큰을 요구하고 상품명에는 가중치 5를 준다.
검색 쿼리에서 내장 nori 분석기를 명시해 품사 필터로 조사 등을 제외한다. 예: 주스를 → 주스.
색인 분석기는 기존 korean 그대로다. 쿼리의 명시적 analyzer가 매핑의 기본 search_analyzer보다 우선한다.
삭제 상품은 제외하며, 카테고리가 있으면 keyword 필드에 term 필터를 적용한다.
관련도(_score) 내림차순, 동점이면 숫자 productId 오름차순으로 정렬한다.
응답 필드는 DB 검색과 같은 items, page, size, hasNext다. 관련도 점수는 정렬에 사용하며 응답에는 넣지 않는다.

from/size 방식으로 처음 10,000건 안에서만 페이지를 제공한다.
범위 안에서 한 건 더 조회해 hasNext를 판단하고 마지막 범위에서는 조회 가능한 만큼 반환한다.
범위 밖 요청은 400이며, 해당 ES API의 검색 저장소 오류는 503으로 응답한다.
전체 일치 문서 수는 요청하지 않는다.

```text
ElasticsearchProductSearchController → ElasticsearchProductSearchService → Elasticsearch
```

DB는 LIKE 부분 검색·ID순, ES는 분석기 기반 검색·관련도순이라 결과와 순서가 다를 수 있다.
속도·품질 비교에서는 이 차이를 별도로 기록한다. 로컬 1차 측정은 아래 결과를 참고하며, 동일 검색 의미에서 엔진만 교체한 개선율로 보지 않는다.

## 통합 검사

실행 중인 로컬 PostgreSQL·Elasticsearch와 Nori가 필요하다. DB 검사 상품은 각 테스트 후 롤백한다.

```powershell
.\gradlew.bat integrationTest
```

Controller부터 실제 DB까지 MockMvc로 검사한다. 모킹한 DB가 아니며 실제 TCP 서버 접속은 별도 확인한다.
검색·카테고리·삭제 제외, 페이징, 입력 검증, LIKE 특수문자, 영문 대소문자 처리를 확인한다.
ES 검사에서는 실제 연결·매핑·한국어 분석을 확인한다. study-products 인덱스가 없으면 생성하고 문서는 넣지 않는다.
ES API 검사에서는 고유 ID의 검사 문서만 잠시 저장·삭제하며 검색·필터·가중치·페이징·입력 처리를 확인한다.
기본 test 작업에서는 로컬 DB·ES가 필요한 통합 검사를 제외한다.

## Elasticsearch 문서와 인덱스 준비

`search/document/ProductDocument.java`는 DB Entity와 별개인 ES 문서다.
ES 문서 식별용 id는 문자열, 숫자 정렬용 productId는 long으로 구분한다.
상품명·설명은 한국어 분석기를 사용하는 text, 카테고리는 keyword, 삭제 여부는 boolean으로 정의한다.
`elasticsearch/product-settings.json`은 Nori 기반 korean 분석기와 단일 노드용 샤드·레플리카 설정이다.

빈 인덱스 준비:

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=init-search --spring.main.web-application-type=none"
```

`SearchIndexInitializer`가 없을 때만 study-products 인덱스를 만든다.
기존 인덱스의 설정·데이터를 덮어쓰지 않으며, 일반 실행에서는 초기화 작업을 수행하지 않는다.
기존 인덱스의 매핑을 바꾸려면 별도 변경·재색인 절차가 필요하다.
상품 색인은 아래 모드에서 실행한다.

## DB 상품 배치 색인

서버와 상품 수정 작업을 멈춘 상태에서 실행한다.

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=index-products --spring.main.web-application-type=none"
```

```text
SearchIndexInitializer: 인덱스 준비
  → ProductIndexRunner
  → ProductIndexService: DB 500개 조회 → 문서 변환 → Bulk 저장 반복
  → 마지막에 refresh하고 저장 문서 수 확인
```

배치 크기는 search.index-batch-size로 설정한다(1~5000, 기본 500).
DB 조회는 마지막 ID 다음부터 진행한다. 배치별 읽기 트랜잭션을 끝내고 ES 저장 요청을 보낸다.
상품 ID를 문서 ID로 사용하므로 재실행하면 같은 문서를 갱신한다.
일부 Bulk 항목이 실패하면 예외로 중단한다. 원인을 해결한 뒤 재실행할 수 있다.
이미 성공한 묶음은 남아 있으며 전체 색인이 하나의 트랜잭션으로 롤백되는 것은 아니다.
전체 색인은 현재 DB에 있는 상품만 반영하므로, 물리 삭제된 상품의 오래된 ES 문서는 정리하지 않는다.

단건 반영은 `ProductIndexService.syncProduct(productId)`에서 처리한다.
DB에 상품이 있으면 같은 ID의 ES 문서를 저장·갱신하고, 없으면 해당 문서를 삭제한다.
논리 삭제는 `deleted=true`를 반영하며 검색 API에서 제외한다.
`ProductCommandService`의 등록·수정·논리 삭제는 `ProductChangedEvent`를 발행한다.
`ProductIndexSyncListener`가 `AFTER_COMMIT` 시점에 단건 반영 함수를 호출한다. 롤백되면 실행하지 않는다.
리스너는 `ProductIndexRetryService`를 통해 매 시도마다 새 읽기 트랜잭션으로 상품을 조회한다. 같은 요청 스레드에서 동기 실행한다.
아직 상품 변경 REST API·화면은 추가하지 않았다. 다른 코드에서 Repository를 직접 변경하면 이 이벤트가 발행되지 않는다.
리스너에서 ES 반영에 실패하면 상품 ID와 오류를 로그에 남기며 DB 커밋은 유지한다.
연결 오류·일시적 데이터 접근 오류와 ES 429·502·503·504 응답은 최초 시도 후 최대 3회 재시도한다.
대기 간격은 기본 0.5초·1초·2초이며 `search.sync-retry-delay-ms`로 초기 간격을 조정한다.
잘못된 입력·매핑 등 재시도 대상이 아닌 오류는 바로 실패 로그를 남긴다.
재시도를 소진하면 로그의 ID로 수동 재처리한다. 재시도 대기만큼 상품 변경 요청의 응답도 늦어질 수 있다.
실패 작업을 영속 저장하지 않으므로 프로세스 종료 후 자동 복구는 지원하지 않는다.
프로세스 종료나 동시 수정의 순서 역전까지 보장하는 구조는 아니며, 운영 수준 보장은 별도 보완이 필요하다.
ES 오류는 호출자에게 전달하며, 원인 해결 후 같은 ID로 재호출할 수 있다.
매 호출마다 강제 refresh하지 않으므로 검색 결과 반영에는 refresh 주기만큼 지연이 있을 수 있다.

### 실패한 상품 한 건 수동 재처리

로그의 `productId`를 확인하고, 오류 원인을 해결한 뒤 해당 ID로 실행한다.
아래 123은 예시이므로 실제 실패 ID로 바꾼다. 기존 검색 인덱스가 준비되어 있어야 한다.

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=sync-product --spring.main.web-application-type=none --product-id=123"
```

`ProductSyncRunner` → `syncProduct(123)` → DB 현재 값 기준으로 ES 저장·갱신 또는 삭제.
DB 자체를 수정하거나 커밋을 되돌리지 않는다. 같은 ID로 재실행할 수 있다.
성공 시 `Product sync completed`를 남기며, 실패하면 명령이 오류로 종료된다.
검색에 나타나는 시점은 ES refresh 주기의 영향을 받는다.
일반 서버 실행에는 이 모드를 켜지 않는다. `seed`, `index-products` 모드와 함께 사용하지 않는다.

전체 색인·재실행 검사:

```powershell
.\gradlew.bat indexingTest
```

이 검사는 실제 study-products에 전체 DB 상품을 두 번 반영하고 문서 수와 샘플 내용을 확인한다.
일반 test·integrationTest에서는 전체 색인을 실행하지 않는다.
초기 검증에서는 9,707개를 500개씩 총 20묶음으로 처리했고, 재실행 후에도 문서 수가 9,707개로 유지됐다.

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

## 검색 결과 비교 실험

```powershell
.\gradlew.bat comparisonTest
```

실제 상품을 수정하지 않고 같은 검색어의 DB·ES 상위 결과를 기록한다.
코드는 `comparison/SearchComparisonTest`, 결과는 `build/reports/comparison/improved-results.md`에 있다.
[비교 목표와 1차 관찰](docs/comparison/README.md)에 기준과 한계를 정리했다.
기존 OR·조사 유지 AND·조사 제외 AND를 비교한 뒤 API에 내장 nori + cross_fields + AND를 적용했다.
조사 포함 검색·필드에 나뉜 단어 검색을 포함한 통합 검사 14개가 통과했다. 상품 종류 구분은 카테고리 필터가 필요할 수 있다.
품질 검토와 별도 HTTP 응답 시간 측정을 아래 문서에 나눠 기록했다.

검색어 5개의 기대 상품과 실제 상위 결과는 [품질 검토](docs/comparison/quality-review.md)에 정리했다.
조사 처리·여러 단어 검색을 확인했고, 상품 종류 불일치·설명 부족은 한계로 남겼다. 별도 속도 측정은 다음 절을 참고한다.

## 로컬 HTTP 응답 시간 측정

```powershell
.\gradlew.bat performanceTest
```

SearchPerformanceTest는 기본적으로 원본 데이터에 실제 HTTP 요청을 순차 전송한다.
검색어 8개, 같은 JVM에서 3회차, 회차·검색어·API별 준비 20회 후 100회 측정한다.
결과는 새 폴더에 저장하며 일반 test에서는 생성·인덱스·비교·성능 작업을 제외한다.

| 비교 | 기록 |
| --- | --- |
| 원본 9,707개 | [인덱스·실행 계획 점검과 3회차 비교](docs/comparison/trgm-9707/README.md) |
| 분리한 10만 개 | [생성·3회차 비교·조건과 한계](docs/comparison/scale-100k/README.md) |
| k6 동시 요청 1·5·10·20 | [새 k6 측정 결과·집계 JSON](docs/comparison/k6-100k/README.md) |
| 데이터 생성·일치 비율 | [생성 검증](docs/comparison/scale-100k/dataset-manifest.md) |

두 규모 본 측정 총 24,000회가 정상 응답했다. ES가 항상 빠르지는 않았고,
DB 인덱스·계획 정책 조정으로 여러 검색의 응답 시간을 줄일 수 있었다.
검색 의미·정렬·결과 수와 실행 시점도 달라 엔진만 교체한 동일 쿼리의 개선율로 표현하지 않는다.

10만 개는 기존 행을 복제한 속도 실험용 데이터다. 새로운 상품 10만 종류나 품질 평가 데이터가 아니다.
prepareScaleDataset은 benchmark_100k 스키마와 study-products-benchmark-100k 인덱스만 생성·반영한다.
performanceTest -PbenchmarkSchema=benchmark_100k로 같은 API의 연결 대상을 실험 데이터로 바꾼다.
전체 실행 순서는 위 10만 개 문서에 있다. 이미 적용한 인덱스나 과거 결과를 자동 삭제하지 않는다.

일반 실행은 public.study_product와 study-products를 사용한다.
DB 인덱스 두 개는 각 테이블에 추가됐고 force_custom_plan은 -PbenchmarkCustomPlan=true 측정 연결에만 적용했다.
일반 앱 연결·전역 DB의 계획 정책은 바꾸지 않았다. 원본 값과 ES 9,707개도 유지했다.
ES 대상은 search.index-name으로 설정하며 기본값은 SEARCH_INDEX 환경변수 또는 study-products다.

이전 단일 실행 1,000회 기록은 [예비 측정](docs/comparison/performance-summary.md)에 보존한다.

## k6 동시 검색 부하

k6는 별도 프로그램이며 Spring 구현 의존성을 추가하지 않는다.
프로젝트의 load-tests/k6/search.js에 API·가상 사용자·준비 및 측정 조건을 정의했다.

```powershell
.\gradlew.bat k6LoadTest -Pk6Candidate=A
.\gradlew.bat k6LoadTest -Pk6Candidate=B
.\gradlew.bat k6LoadTest -Pk6Candidate=C
```

PATH에 k6가 없으면 -Pk6Executable로 실제 실행 파일 경로를 지정한다.
Java 17과 기존 10만 개 DB·ES·A용 복사 테이블·B 인덱스가 준비되어 있어야 한다.
K6SearchLoadTest는 앱을 준비하고 외부 k6 프로세스를 실행하며 요청 전송·집계는 k6가 맡는다.

k6 2.3.0, VUs 1·5·10·20, 준비 3초 후 측정 요청 발행 10초의 단일 탐색이다.
준비 제외 95,401회 모두 정상 응답했다. 동시 20 VUs에서 B p95 32.9ms·1,777건/초, C p95 12.7ms·2,344건/초였다.
B의 p50은 C보다 낮았고 모든 요청이 ES에서 빠른 것은 아니다. 로컬·단기·인위적 검색어 혼합의 한계가 있다.

[스크립트 실행 안내](load-tests/k6/README.md) / [k6 조건·결과](docs/comparison/k6-100k/README.md).
[이전 Java HttpClient 측정](docs/comparison/concurrent-100k/README.md)은 보관했으며 k6 결과로 바꾸어 적지 않았다.
두 측정은 시간 정의·집계·부하 발생기가 다르므로 수치를 합치지 않는다. 일반 앱 설정과 원본 상품 값은 유지했다.

## RAG 평가 준비

기존 Spring AI + pgvector 챗봇을 평가하기 위한 [Ragas 도구](evaluation/rag/README.md)와
[질문 10개·기대 결과 초안](evaluation/rag/questions.md)을 추가했다.
상품 15개는 로컬 원본 DB, FAQ 5개는 기존 초기화 SQL에 근거한다.
현재는 입력·오류 처리·지표 구성 검증까지 완료했으며, 실제 챗봇 실행 결과 수집·API 채점·개선 전후 수치는 아직 없다.
Python 평가는 기존 Spring 서비스 구현을 대체하지 않는다.
