# DB 실행 계획

실제 API와 같은 검색 조건·정렬·조회 필드·13건 제한(다음 페이지 확인 포함)을 사용한 대표 쿼리다.
EXPLAIN ANALYZE의 바인딩 실행 계획이며, HTTP 측정 자체의 시간은 아니다.

## 주스

DB 전체 일치 건수: 795

```text
Limit  (cost=0.29..1347.19 rows=13 width=169) (actual time=3.044..21.281 rows=13 loops=1)
  Buffers: shared hit=6142
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=64 width=169) (actual time=3.041..21.273 rows=13 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%주스%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%주스%'::text)))
        Rows Removed by Filter: 6137
        Buffers: shared hit=6142
Planning Time: 0.141 ms
Execution Time: 21.317 ms
```

## 사과 주스

DB 전체 일치 건수: 0

```text
Limit  (cost=0.29..4310.36 rows=13 width=169) (actual time=361.923..361.925 rows=0 loops=1)
  Buffers: shared hit=99822
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=20 width=169) (actual time=361.920..361.920 rows=0 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%사과 주스%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text)))
        Rows Removed by Filter: 100000
        Buffers: shared hit=99822
Planning Time: 0.275 ms
Execution Time: 361.963 ms
```

## 주스를

DB 전체 일치 건수: 32

```text
Limit  (cost=0.29..4310.36 rows=13 width=169) (actual time=3.327..131.682 rows=13 loops=1)
  Buffers: shared hit=39710
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=20 width=169) (actual time=3.326..131.672 rows=13 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%주스를%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text)))
        Rows Removed by Filter: 39758
        Buffers: shared hit=39710
Planning Time: 0.154 ms
Execution Time: 131.724 ms
```

## 초콜릿 과자

DB 전체 일치 건수: 0

```text
Limit  (cost=0.29..4310.36 rows=13 width=169) (actual time=366.124..366.126 rows=0 loops=1)
  Buffers: shared hit=99822
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=20 width=169) (actual time=366.120..366.121 rows=0 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%초콜릿 과자%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text)))
        Rows Removed by Filter: 100000
        Buffers: shared hit=99822
Planning Time: 0.172 ms
Execution Time: 366.161 ms
```

## 녹차라떼

DB 전체 일치 건수: 11

```text
Limit  (cost=0.29..4310.36 rows=13 width=169) (actual time=26.650..355.978 rows=11 loops=1)
  Buffers: shared hit=99822
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=20 width=169) (actual time=26.648..355.950 rows=11 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%녹차라떼%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text)))
        Rows Removed by Filter: 99989
        Buffers: shared hit=99822
Planning Time: 0.147 ms
Execution Time: 356.028 ms
```

## 초콜릿

DB 전체 일치 건수: 3691

```text
Limit  (cost=0.29..4310.36 rows=13 width=169) (actual time=2.276..3.483 rows=13 loops=1)
  Buffers: shared hit=656
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=20 width=169) (actual time=2.274..3.478 rows=13 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%초콜릿%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text)))
        Rows Removed by Filter: 643
        Buffers: shared hit=656
Planning Time: 0.189 ms
Execution Time: 3.507 ms
```

## 아메리카노

DB 전체 일치 건수: 755

```text
Limit  (cost=0.29..4310.36 rows=13 width=169) (actual time=8.536..17.095 rows=13 loops=1)
  Buffers: shared hit=5527
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=20 width=169) (actual time=8.534..17.090 rows=13 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%아메리카노%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text)))
        Rows Removed by Filter: 5519
        Buffers: shared hit=5527
Planning Time: 0.161 ms
Execution Time: 17.118 ms
```

## 존재하지않는상품검증

DB 전체 일치 건수: 0

```text
Limit  (cost=0.29..4310.36 rows=13 width=169) (actual time=315.198..315.200 rows=0 loops=1)
  Buffers: shared hit=99822
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6631.16 rows=20 width=169) (actual time=315.194..315.195 rows=0 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%존재하지않는상품검증%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text)))
        Rows Removed by Filter: 100000
        Buffers: shared hit=99822
Planning Time: 0.174 ms
Execution Time: 315.230 ms
```

