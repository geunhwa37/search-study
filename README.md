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
- [ ] DB 검색 API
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
현재는 상품 데이터 준비 단계이며, 검색 API는 아직 없다.
브라우저로 루트 주소에 접속하면 404가 나오는 것이 정상이다.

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
