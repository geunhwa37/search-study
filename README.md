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
- [ ] 상품 모델·데이터 준비와 DB 검색
- [ ] ES 매핑·분석기와 배치 색인
- [ ] ES 검색·필터·응답 구현
- [ ] 비교 실험과 결과·한계 정리

코드는 파일별로 목적을 설명한 뒤 작성하고, 검증한 작업 단위별로 커밋한다.

## 환경

현재 Java 17, Spring Boot 3.4.5, Gradle 8.13을 사용한다.
PostgreSQL·Elasticsearch·Nori 연동은 구현 단계에서 추가한다.
기존 로컬 실습 DB·ES 컨테이너와 상품 데이터는 이후 활용할 수 있다.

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

현재는 Spring Boot 서버의 기본 구성 단계이며, 검색 API는 아직 없다.
브라우저로 루트 주소에 접속하면 404가 나오는 것이 정상이다.
