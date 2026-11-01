# DB 실행 계획

실제 API와 같은 검색 조건·정렬·조회 필드·13건 제한(다음 페이지 확인 포함)을 사용한 대표 쿼리다.
EXPLAIN ANALYZE의 바인딩 실행 계획이며, HTTP 측정 자체의 시간은 아니다.

## 주스

DB 전체 일치 건수: 77

```text
Limit  (cost=438.22..438.23 rows=6 width=169) (actual time=31.111..31.115 rows=13 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.22..438.23 rows=6 width=169) (actual time=31.108..31.109 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 32kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=6 width=169) (actual time=4.070..31.057 rows=77 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%주스%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%주스%'::text)))
              Rows Removed by Filter: 9630
              Buffers: shared hit=244
Planning Time: 0.143 ms
Execution Time: 31.141 ms
```

## 사과 주스

DB 전체 일치 건수: 0

```text
Limit  (cost=438.15..438.15 rows=2 width=169) (actual time=28.807..28.808 rows=0 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.15..438.15 rows=2 width=169) (actual time=28.805..28.806 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=2 width=169) (actual time=28.800..28.800 rows=0 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%사과 주스%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text)))
              Rows Removed by Filter: 9707
              Buffers: shared hit=244
Planning Time: 0.084 ms
Execution Time: 28.825 ms
```

## 주스를

DB 전체 일치 건수: 3

```text
Limit  (cost=438.15..438.15 rows=2 width=169) (actual time=28.057..28.059 rows=3 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.15..438.15 rows=2 width=169) (actual time=28.056..28.057 rows=3 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 26kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=2 width=169) (actual time=22.994..28.048 rows=3 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%주스를%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text)))
              Rows Removed by Filter: 9704
              Buffers: shared hit=244
Planning Time: 0.063 ms
Execution Time: 28.073 ms
```

## 초콜릿 과자

DB 전체 일치 건수: 0

```text
Limit  (cost=438.15..438.15 rows=2 width=169) (actual time=27.179..27.180 rows=0 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.15..438.15 rows=2 width=169) (actual time=27.178..27.179 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=2 width=169) (actual time=27.174..27.174 rows=0 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%초콜릿 과자%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text)))
              Rows Removed by Filter: 9707
              Buffers: shared hit=244
Planning Time: 0.074 ms
Execution Time: 27.196 ms
```

## 녹차라떼

DB 전체 일치 건수: 1

```text
Limit  (cost=438.15..438.15 rows=2 width=169) (actual time=25.624..25.625 rows=1 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.15..438.15 rows=2 width=169) (actual time=25.623..25.624 rows=1 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=2 width=169) (actual time=13.583..25.616 rows=1 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%녹차라떼%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text)))
              Rows Removed by Filter: 9706
              Buffers: shared hit=244
Planning Time: 0.101 ms
Execution Time: 25.642 ms
```

## 초콜릿

DB 전체 일치 건수: 358

```text
Limit  (cost=438.15..438.15 rows=2 width=169) (actual time=27.592..27.596 rows=13 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.15..438.15 rows=2 width=169) (actual time=27.591..27.593 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 30kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=2 width=169) (actual time=0.027..27.465 rows=358 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%초콜릿%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text)))
              Rows Removed by Filter: 9349
              Buffers: shared hit=244
Planning Time: 0.117 ms
Execution Time: 27.617 ms
```

## 아메리카노

DB 전체 일치 건수: 73

```text
Limit  (cost=438.15..438.15 rows=2 width=169) (actual time=26.408..26.411 rows=13 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.15..438.15 rows=2 width=169) (actual time=26.406..26.408 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 29kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=2 width=169) (actual time=0.099..26.371 rows=73 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%아메리카노%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text)))
              Rows Removed by Filter: 9634
              Buffers: shared hit=244
Planning Time: 0.076 ms
Execution Time: 26.425 ms
```

## 존재하지않는상품검증

DB 전체 일치 건수: 0

```text
Limit  (cost=438.15..438.15 rows=2 width=169) (actual time=29.382..29.384 rows=0 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.15..438.15 rows=2 width=169) (actual time=29.380..29.381 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=2 width=169) (actual time=29.372..29.372 rows=0 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%존재하지않는상품검증%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text)))
              Rows Removed by Filter: 9707
              Buffers: shared hit=244
Planning Time: 0.165 ms
Execution Time: 29.414 ms
```

