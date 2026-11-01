# DB 실행 계획

실제 API와 같은 검색 조건·정렬·조회 필드·13건 제한(다음 페이지 확인 포함)을 사용한 대표 쿼리다.
EXPLAIN ANALYZE의 바인딩 실행 계획이며, HTTP 측정 자체의 시간은 아니다.

## 주스

DB 전체 일치 건수: 77

```text
Limit  (cost=438.22..438.23 rows=6 width=169) (actual time=28.334..28.339 rows=13 loops=1)
  Buffers: shared hit=244
  ->  Sort  (cost=438.22..438.23 rows=6 width=169) (actual time=28.330..28.333 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 32kB
        Buffers: shared hit=244
        ->  Seq Scan on study_product  (cost=0.00..438.14 rows=6 width=169) (actual time=0.361..28.284 rows=77 loops=1)
              Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%주스%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%주스%'::text)))
              Rows Removed by Filter: 9630
              Buffers: shared hit=244
Planning:
  Buffers: shared hit=15
Planning Time: 2.702 ms
Execution Time: 28.381 ms
```

## 사과 주스

DB 전체 일치 건수: 0

```text
Limit  (cost=80.76..80.77 rows=2 width=169) (actual time=1.917..1.919 rows=0 loops=1)
  Buffers: shared hit=17
  ->  Sort  (cost=80.76..80.77 rows=2 width=169) (actual time=1.914..1.916 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=17
        ->  Bitmap Heap Scan on study_product  (cost=73.26..80.75 rows=2 width=169) (actual time=1.904..1.905 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%사과 주스%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text) AND (NOT deleted)))
              Buffers: shared hit=17
              ->  BitmapOr  (cost=73.26..73.26 rows=2 width=0) (actual time=1.797..1.798 rows=0 loops=1)
                    Buffers: shared hit=17
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..30.25 rows=1 width=0) (actual time=1.681..1.681 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%사과 주스%'::text)
                          Buffers: shared hit=7
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..43.00 rows=1 width=0) (actual time=0.066..0.066 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text)
                          Buffers: shared hit=10
Planning:
  Buffers: shared hit=4
Planning Time: 0.229 ms
Execution Time: 2.366 ms
```

## 주스를

DB 전체 일치 건수: 3

```text
Limit  (cost=37.43..37.44 rows=2 width=169) (actual time=0.161..0.163 rows=3 loops=1)
  Buffers: shared hit=10
  ->  Sort  (cost=37.43..37.44 rows=2 width=169) (actual time=0.160..0.162 rows=3 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 26kB
        Buffers: shared hit=10
        ->  Bitmap Heap Scan on study_product  (cost=29.93..37.42 rows=2 width=169) (actual time=0.141..0.154 rows=3 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%주스를%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text) AND (NOT deleted)))
              Heap Blocks: exact=3
              Buffers: shared hit=10
              ->  BitmapOr  (cost=29.93..29.93 rows=2 width=0) (actual time=0.123..0.123 rows=0 loops=1)
                    Buffers: shared hit=7
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..12.84 rows=1 width=0) (actual time=0.065..0.065 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%주스를%'::text)
                          Buffers: shared hit=3
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..17.09 rows=1 width=0) (actual time=0.057..0.058 rows=3 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text)
                          Buffers: shared hit=4
Planning:
  Buffers: shared hit=4
Planning Time: 0.094 ms
Execution Time: 0.185 ms
```

## 초콜릿 과자

DB 전체 일치 건수: 0

```text
Limit  (cost=102.43..102.43 rows=2 width=169) (actual time=0.199..0.200 rows=0 loops=1)
  Buffers: shared hit=26
  ->  Sort  (cost=102.43..102.43 rows=2 width=169) (actual time=0.198..0.199 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=26
        ->  Bitmap Heap Scan on study_product  (cost=94.92..102.42 rows=2 width=169) (actual time=0.195..0.196 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%초콜릿 과자%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text) AND (NOT deleted)))
              Rows Removed by Index Recheck: 5
              Heap Blocks: exact=4
              Buffers: shared hit=26
              ->  BitmapOr  (cost=94.92..94.92 rows=2 width=0) (actual time=0.159..0.160 rows=0 loops=1)
                    Buffers: shared hit=22
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..38.96 rows=1 width=0) (actual time=0.058..0.058 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%초콜릿 과자%'::text)
                          Buffers: shared hit=9
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..55.96 rows=1 width=0) (actual time=0.101..0.101 rows=5 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text)
                          Buffers: shared hit=13
Planning:
  Buffers: shared hit=4
Planning Time: 0.099 ms
Execution Time: 0.221 ms
```

## 녹차라떼

DB 전체 일치 건수: 1

```text
Limit  (cost=59.10..59.10 rows=2 width=169) (actual time=0.143..0.146 rows=1 loops=1)
  Buffers: shared hit=13
  ->  Sort  (cost=59.10..59.10 rows=2 width=169) (actual time=0.142..0.144 rows=1 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=13
        ->  Bitmap Heap Scan on study_product  (cost=51.59..59.09 rows=2 width=169) (actual time=0.135..0.137 rows=1 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%녹차라떼%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text) AND (NOT deleted)))
              Heap Blocks: exact=1
              Buffers: shared hit=13
              ->  BitmapOr  (cost=51.59..51.59 rows=2 width=0) (actual time=0.122..0.123 rows=0 loops=1)
                    Buffers: shared hit=12
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..21.54 rows=1 width=0) (actual time=0.029..0.029 rows=1 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=5
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..30.04 rows=1 width=0) (actual time=0.092..0.092 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=7
Planning:
  Buffers: shared hit=4
Planning Time: 0.175 ms
Execution Time: 0.180 ms
```

## 초콜릿

DB 전체 일치 건수: 358

```text
Limit  (cost=37.43..37.44 rows=2 width=169) (actual time=1.500..1.503 rows=13 loops=1)
  Buffers: shared hit=111
  ->  Sort  (cost=37.43..37.44 rows=2 width=169) (actual time=1.499..1.501 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 30kB
        Buffers: shared hit=111
        ->  Bitmap Heap Scan on study_product  (cost=29.93..37.42 rows=2 width=169) (actual time=0.086..1.369 rows=358 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%초콜릿%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text) AND (NOT deleted)))
              Heap Blocks: exact=104
              Buffers: shared hit=111
              ->  BitmapOr  (cost=29.93..29.93 rows=2 width=0) (actual time=0.054..0.054 rows=0 loops=1)
                    Buffers: shared hit=7
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..12.84 rows=1 width=0) (actual time=0.019..0.019 rows=74 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%초콜릿%'::text)
                          Buffers: shared hit=3
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..17.09 rows=1 width=0) (actual time=0.034..0.034 rows=337 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text)
                          Buffers: shared hit=4
Planning:
  Buffers: shared hit=4
Planning Time: 0.125 ms
Execution Time: 1.530 ms
```

## 아메리카노

DB 전체 일치 건수: 73

```text
Limit  (cost=80.76..80.77 rows=2 width=169) (actual time=0.496..0.500 rows=13 loops=1)
  Buffers: shared hit=61
  ->  Sort  (cost=80.76..80.77 rows=2 width=169) (actual time=0.495..0.497 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 29kB
        Buffers: shared hit=61
        ->  Bitmap Heap Scan on study_product  (cost=73.26..80.75 rows=2 width=169) (actual time=0.204..0.465 rows=73 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%아메리카노%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text) AND (NOT deleted)))
              Heap Blocks: exact=44
              Buffers: shared hit=61
              ->  BitmapOr  (cost=73.26..73.26 rows=2 width=0) (actual time=0.182..0.183 rows=0 loops=1)
                    Buffers: shared hit=17
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..30.25 rows=1 width=0) (actual time=0.053..0.054 rows=33 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%아메리카노%'::text)
                          Buffers: shared hit=7
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..43.00 rows=1 width=0) (actual time=0.128..0.128 rows=59 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text)
                          Buffers: shared hit=10
Planning:
  Buffers: shared hit=4
Planning Time: 0.119 ms
Execution Time: 0.526 ms
```

## 존재하지않는상품검증

DB 전체 일치 건수: 0

```text
Limit  (cost=189.09..189.09 rows=2 width=169) (actual time=0.166..0.167 rows=0 loops=1)
  Buffers: shared hit=42
  ->  Sort  (cost=189.09..189.09 rows=2 width=169) (actual time=0.165..0.166 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=42
        ->  Bitmap Heap Scan on study_product  (cost=181.58..189.08 rows=2 width=169) (actual time=0.163..0.163 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%존재하지않는상품검증%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text) AND (NOT deleted)))
              Buffers: shared hit=42
              ->  BitmapOr  (cost=181.58..181.58 rows=2 width=0) (actual time=0.162..0.162 rows=0 loops=1)
                    Buffers: shared hit=42
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..73.79 rows=1 width=0) (actual time=0.066..0.066 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%존재하지않는상품검증%'::text)
                          Buffers: shared hit=17
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..107.79 rows=1 width=0) (actual time=0.096..0.096 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text)
                          Buffers: shared hit=25
Planning:
  Buffers: shared hit=4
Planning Time: 0.097 ms
Execution Time: 0.186 ms
```

