# k6 검색 부하 테스트

k6는 Spring 라이브러리가 아니라 별도 실행 프로그램이다. 프로젝트에는 search.js만 두며 Node.js·npm도 필요하지 않다.

## 볼 곳

- search.js 상단: 검색 API 주소·후보·가상 사용자 수·준비 및 측정 시간.
- options.scenarios: constant-vus로 정한 수의 가상 사용자가 요청을 반복한다.
- default 함수: 검색어를 순환하며 HTTP GET을 보낸다. 응답을 받은 뒤 다음 요청을 보낸다.
- handleSummary: 준비 구간을 제외한 p50·p95·성공 처리량·오류율과 k6 원본 집계 JSON을 저장한다.

## 설치와 실행

공식 k6 실행 파일을 별도 설치하고 k6 version으로 확인한다. Windows 설치 방법은 공식 문서를 참고한다.
https://grafana.com/docs/k6/latest/set-up/install-k6/

Java 17과 기존 DB·ES·10만 개 비교 데이터가 준비된 상태에서 프로젝트 루트에서 실행한다.

```powershell
.\gradlew.bat k6LoadTest -Pk6Candidate=A
.\gradlew.bat k6LoadTest -Pk6Candidate=B
.\gradlew.bat k6LoadTest -Pk6Candidate=C
```

k6가 PATH에 없으면 실행 파일의 실제 경로를 지정한다.

```powershell
.\gradlew.bat k6LoadTest -Pk6Candidate=B "-Pk6Executable=C:\tools\k6\k6.exe"
```

K6SearchLoadTest는 앱을 임의의 로컬 포트에서 실행하고 실제 k6 프로세스를 호출한다.
Java가 부하를 만드는 것이 아니라 앱 준비·설정 확인·원본 보호 검사만 담당한다.
앱은 실행이 끝나면 닫힌다. Spring 구현 의존성이나 일반 앱 설정은 바꾸지 않는다.

## 직접 k6로 실행

미리 원하는 데이터·설정으로 실행한 앱이 있다면 다음처럼 호출할 수 있다.
일반 앱 기본 데이터는 9,707개이므로 10만 개 DB 검증을 하려면 대상 스키마까지 맞춰야 한다.

```powershell
k6 run -e BASE_URL=http://127.0.0.1:18080 -e CANDIDATE=C -e VUS=20 -e REPORT_DIR=. load-tests/k6/search.js
```

A=인덱스 없는 DB, B=인덱스·실행 계획 조정 DB, C=ES다.
VUS는 1·5·10·20 중 하나이며 준비 3초 후 측정 요청 발행 10초가 기본이다.
DB 후보는 기존 기준 파일과 결과가 같은지 사전 검증한다. 데이터가 다르면 측정 전에 실패한다.

## 결과

build/reports/k6의 새 실행 폴더에 도구 버전·후보별 요약과 vu-1·vu-5·vu-10·vu-20 결과가 저장된다.
각 VU 폴더의 result.json은 준비 제외 수치, summary.json은 k6 원본 집계 데이터다.
k6 기본 HTTP 지표는 사전 검사·준비도 포함하므로 결과 표는 search_* 측정 구간 지표를 사용한다.

k6 시간은 표준 HTTP duration(sending+waiting+receiving)이다. 기존 Java http.send 전체 시간과 정의·집계가 다르다.
준비 요청이 3초 경계를 넘기면 그 요청은 준비로 분류한다. 측정 구간 시작 요청의 마지막 완료까지 처리량 분모에 포함한다.
기존 Java 수치를 k6 결과로 바꾸어 적지 않는다. k6 재측정 결과는 별도 문서에 보관한다.

공식 문서:
- https://grafana.com/docs/k6/latest/using-k6/scenarios/executors/constant-vus/
- https://grafana.com/docs/k6/latest/results-output/end-of-test/custom-summary/
