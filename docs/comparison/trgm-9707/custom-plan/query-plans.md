# DB 실행 계획

실제 API와 같은 검색 조건·정렬·조회 필드·13건 제한(다음 페이지 확인 포함)을 사용한 대표 쿼리다.
EXPLAIN ANALYZE의 바인딩 실행 계획이며, HTTP 측정 자체의 시간은 아니다.

## 주스

DB 전체 일치 건수: 77

```text
Limit  (cost=438.22..438.23 rows=6 width=169) (actual time=35.508..35.540 rows=13 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.22..438.23 rows=6 width=169) (actual time=35.504..35.532 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 32kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=6 width=169) (actual time=0.321..35.402 rows=77 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%주스%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%주스%'::text)))
              Rows Removed by Filter: 9630
              Buffers: shared hit=244
Planning:
  Buffers: shared hit=15
Planning Time: 6.419 ms
Execution Time: 35.575 ms
```

## 사과 주스

DB 전체 일치 건수: 0

```text
Limit  (cost=89.26..89.27 rows=2 width=169) (actual time=1.199..1.201 rows=0 loops=1)
  Buffers: shared hit=19
  ->  Sort  (cost=89.26..89.27 rows=2 width=169) (actual time=1.197..1.199 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=19
        ->  Bitmap Heap Scan on study_product  (cost=81.76..89.25 rows=2 width=169) (actual time=1.190..1.191 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%사과 주스%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text) AND (NOT deleted)))
              Buffers: shared hit=19
              ->  BitmapOr  (cost=81.76..81.76 rows=2 width=0) (actual time=1.184..1.185 rows=0 loops=1)
                    Buffers: shared hit=19
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..34.50 rows=1 width=0) (actual time=1.107..1.107 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%사과 주스%'::text)
                          Buffers: shared hit=8
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..47.25 rows=1 width=0) (actual time=0.076..0.076 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text)
                          Buffers: shared hit=11
Planning:
  Buffers: shared hit=4
Planning Time: 0.239 ms
Execution Time: 2.529 ms
```

## 주스를

DB 전체 일치 건수: 3

```text
Limit  (cost=45.93..45.94 rows=2 width=169) (actual time=0.153..0.155 rows=3 loops=1)
  Buffers: shared hit=12
  ->  Sort  (cost=45.93..45.94 rows=2 width=169) (actual time=0.152..0.153 rows=3 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 26kB
        Buffers: shared hit=12
        ->  Bitmap Heap Scan on study_product  (cost=38.43..45.92 rows=2 width=169) (actual time=0.135..0.145 rows=3 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%주스를%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text) AND (NOT deleted)))
              Heap Blocks: exact=3
              Buffers: shared hit=12
              ->  BitmapOr  (cost=38.43..38.43 rows=2 width=0) (actual time=0.118..0.118 rows=0 loops=1)
                    Buffers: shared hit=9
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..17.09 rows=1 width=0) (actual time=0.077..0.077 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%주스를%'::text)
                          Buffers: shared hit=4
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..21.34 rows=1 width=0) (actual time=0.040..0.040 rows=3 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text)
                          Buffers: shared hit=5
Planning:
  Buffers: shared hit=4
Planning Time: 0.103 ms
Execution Time: 0.174 ms
```

## 초콜릿 과자

DB 전체 일치 건수: 0

```text
Limit  (cost=110.93..110.93 rows=2 width=169) (actual time=0.211..0.213 rows=0 loops=1)
  Buffers: shared hit=28
  ->  Sort  (cost=110.93..110.93 rows=2 width=169) (actual time=0.211..0.212 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=28
        ->  Bitmap Heap Scan on study_product  (cost=103.42..110.92 rows=2 width=169) (actual time=0.208..0.208 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%초콜릿 과자%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text) AND (NOT deleted)))
              Rows Removed by Index Recheck: 5
              Heap Blocks: exact=4
              Buffers: shared hit=28
              ->  BitmapOr  (cost=103.42..103.42 rows=2 width=0) (actual time=0.172..0.172 rows=0 loops=1)
                    Buffers: shared hit=24
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..43.21 rows=1 width=0) (actual time=0.060..0.060 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%초콜릿 과자%'::text)
                          Buffers: shared hit=10
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..60.21 rows=1 width=0) (actual time=0.111..0.111 rows=5 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text)
                          Buffers: shared hit=14
Planning:
  Buffers: shared hit=4
Planning Time: 0.102 ms
Execution Time: 0.232 ms
```

## 녹차라떼

DB 전체 일치 건수: 1

```text
Limit  (cost=67.60..67.60 rows=2 width=169) (actual time=0.054..0.055 rows=1 loops=1)
  Buffers: shared hit=15
  ->  Sort  (cost=67.60..67.60 rows=2 width=169) (actual time=0.053..0.054 rows=1 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=15
        ->  Bitmap Heap Scan on study_product  (cost=60.09..67.59 rows=2 width=169) (actual time=0.048..0.049 rows=1 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%녹차라떼%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text) AND (NOT deleted)))
              Heap Blocks: exact=1
              Buffers: shared hit=15
              ->  BitmapOr  (cost=60.09..60.09 rows=2 width=0) (actual time=0.041..0.041 rows=0 loops=1)
                    Buffers: shared hit=14
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..25.79 rows=1 width=0) (actual time=0.024..0.024 rows=1 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=6
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..34.29 rows=1 width=0) (actual time=0.016..0.016 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=8
Planning:
  Buffers: shared hit=4
Planning Time: 0.094 ms
Execution Time: 0.084 ms
```

## 초콜릿

DB 전체 일치 건수: 358

```text
Limit  (cost=45.93..45.94 rows=2 width=169) (actual time=1.271..1.274 rows=13 loops=1)
  Buffers: shared hit=113
  ->  Sort  (cost=45.93..45.94 rows=2 width=169) (actual time=1.270..1.271 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 30kB
        Buffers: shared hit=113
        ->  Bitmap Heap Scan on study_product  (cost=38.43..45.92 rows=2 width=169) (actual time=0.076..1.168 rows=358 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%초콜릿%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text) AND (NOT deleted)))
              Heap Blocks: exact=104
              Buffers: shared hit=113
              ->  BitmapOr  (cost=38.43..38.43 rows=2 width=0) (actual time=0.049..0.049 rows=0 loops=1)
                    Buffers: shared hit=9
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..17.09 rows=1 width=0) (actual time=0.019..0.019 rows=74 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%초콜릿%'::text)
                          Buffers: shared hit=4
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..21.34 rows=1 width=0) (actual time=0.029..0.029 rows=337 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text)
                          Buffers: shared hit=5
Planning:
  Buffers: shared hit=4
Planning Time: 0.098 ms
Execution Time: 1.293 ms
```

## 아메리카노

DB 전체 일치 건수: 73

```text
Limit  (cost=89.26..89.27 rows=2 width=169) (actual time=0.408..0.411 rows=13 loops=1)
  Buffers: shared hit=63
  ->  Sort  (cost=89.26..89.27 rows=2 width=169) (actual time=0.408..0.409 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 29kB
        Buffers: shared hit=63
        ->  Bitmap Heap Scan on study_product  (cost=81.76..89.25 rows=2 width=169) (actual time=0.138..0.384 rows=73 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%아메리카노%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text) AND (NOT deleted)))
              Heap Blocks: exact=44
              Buffers: shared hit=63
              ->  BitmapOr  (cost=81.76..81.76 rows=2 width=0) (actual time=0.120..0.120 rows=0 loops=1)
                    Buffers: shared hit=19
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..34.50 rows=1 width=0) (actual time=0.046..0.046 rows=33 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%아메리카노%'::text)
                          Buffers: shared hit=8
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..47.25 rows=1 width=0) (actual time=0.073..0.073 rows=59 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text)
                          Buffers: shared hit=11
Planning:
  Buffers: shared hit=4
Planning Time: 0.098 ms
Execution Time: 0.430 ms
```

## 존재하지않는상품검증

DB 전체 일치 건수: 0

```text
Limit  (cost=197.59..197.59 rows=2 width=169) (actual time=0.524..0.525 rows=0 loops=1)
  Buffers: shared hit=44
  ->  Sort  (cost=197.59..197.59 rows=2 width=169) (actual time=0.523..0.524 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=44
        ->  Bitmap Heap Scan on study_product  (cost=190.08..197.58 rows=2 width=169) (actual time=0.520..0.521 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%존재하지않는상품검증%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text) AND (NOT deleted)))
              Buffers: shared hit=44
              ->  BitmapOr  (cost=190.08..190.08 rows=2 width=0) (actual time=0.519..0.519 rows=0 loops=1)
                    Buffers: shared hit=44
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..78.04 rows=1 width=0) (actual time=0.444..0.444 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%존재하지않는상품검증%'::text)
                          Buffers: shared hit=18
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..112.04 rows=1 width=0) (actual time=0.074..0.074 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text)
                          Buffers: shared hit=26
Planning:
  Buffers: shared hit=4
Planning Time: 0.151 ms
Execution Time: 0.545 ms
```

