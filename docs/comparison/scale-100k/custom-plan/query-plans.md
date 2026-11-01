# DB 실행 계획

실제 API와 같은 검색 조건·정렬·조회 필드·13건 제한(다음 페이지 확인 포함)을 사용한 대표 쿼리다.
EXPLAIN ANALYZE의 바인딩 실행 계획이며, HTTP 측정 자체의 시간은 아니다.

## 주스

DB 전체 일치 건수: 795

```text
Limit  (cost=0.29..1347.04 rows=13 width=170) (actual time=2.059..10.826 rows=13 loops=1)
  Buffers: shared hit=6142
  ->  Index Scan using study_product_pkey on study_product  (cost=0.29..6630.43 rows=64 width=170) (actual time=2.057..10.822 rows=13 loops=1)
        Filter: ((NOT deleted) AND ((lower((name)::text) ~~ '%주스%'::text) OR (lower(COALESCE(description, ''::text)) ~~ '%주스%'::text)))
        Rows Removed by Filter: 6137
        Buffers: shared hit=6142
Planning:
  Buffers: shared hit=15
Planning Time: 0.912 ms
Execution Time: 10.847 ms
```

## 사과 주스

DB 전체 일치 건수: 0

```text
Limit  (cost=161.59..161.62 rows=13 width=170) (actual time=0.166..0.167 rows=0 loops=1)
  Buffers: shared hit=21
  ->  Sort  (cost=161.59..161.64 rows=20 width=170) (actual time=0.165..0.166 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=21
        ->  Bitmap Heap Scan on study_product  (cost=86.10..161.15 rows=20 width=170) (actual time=0.161..0.162 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%사과 주스%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text) AND (NOT deleted)))
              Buffers: shared hit=21
              ->  BitmapOr  (cost=86.10..86.10 rows=20 width=0) (actual time=0.160..0.160 rows=0 loops=1)
                    Buffers: shared hit=21
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..43.05 rows=10 width=0) (actual time=0.075..0.075 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%사과 주스%'::text)
                          Buffers: shared hit=10
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..43.05 rows=10 width=0) (actual time=0.084..0.084 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%사과 주스%'::text)
                          Buffers: shared hit=11
Planning:
  Buffers: shared hit=4
Planning Time: 0.113 ms
Execution Time: 0.241 ms
```

## 주스를

DB 전체 일치 건수: 32

```text
Limit  (cost=109.76..109.79 rows=13 width=170) (actual time=0.132..0.134 rows=13 loops=1)
  Buffers: shared hit=40
  ->  Sort  (cost=109.76..109.81 rows=20 width=170) (actual time=0.132..0.133 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 29kB
        Buffers: shared hit=40
        ->  Bitmap Heap Scan on study_product  (cost=34.27..109.32 rows=20 width=170) (actual time=0.061..0.126 rows=32 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%주스를%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text) AND (NOT deleted)))
              Heap Blocks: exact=32
              Buffers: shared hit=40
              ->  BitmapOr  (cost=34.27..34.27 rows=20 width=0) (actual time=0.050..0.051 rows=0 loops=1)
                    Buffers: shared hit=8
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..17.13 rows=10 width=0) (actual time=0.013..0.014 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%주스를%'::text)
                          Buffers: shared hit=4
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..17.13 rows=10 width=0) (actual time=0.036..0.036 rows=32 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%주스를%'::text)
                          Buffers: shared hit=4
Planning:
  Buffers: shared hit=4
Planning Time: 0.064 ms
Execution Time: 0.170 ms
```

## 초콜릿 과자

DB 전체 일치 건수: 0

```text
Limit  (cost=187.50..187.53 rows=13 width=170) (actual time=0.289..0.290 rows=0 loops=1)
  Buffers: shared hit=81
  ->  Sort  (cost=187.50..187.55 rows=20 width=170) (actual time=0.289..0.289 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=81
        ->  Bitmap Heap Scan on study_product  (cost=112.02..187.07 rows=20 width=170) (actual time=0.287..0.287 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%초콜릿 과자%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text) AND (NOT deleted)))
              Rows Removed by Index Recheck: 51
              Heap Blocks: exact=51
              Buffers: shared hit=81
              ->  BitmapOr  (cost=112.02..112.02 rows=20 width=0) (actual time=0.164..0.164 rows=0 loops=1)
                    Buffers: shared hit=30
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..56.00 rows=10 width=0) (actual time=0.027..0.027 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%초콜릿 과자%'::text)
                          Buffers: shared hit=13
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..56.00 rows=10 width=0) (actual time=0.136..0.136 rows=51 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%초콜릿 과자%'::text)
                          Buffers: shared hit=17
Planning:
  Buffers: shared hit=4
Planning Time: 0.065 ms
Execution Time: 0.303 ms
```

## 녹차라떼

DB 전체 일치 건수: 11

```text
Limit  (cost=135.67..135.70 rows=13 width=170) (actual time=0.073..0.074 rows=11 loops=1)
  Buffers: shared hit=25
  ->  Sort  (cost=135.67..135.72 rows=20 width=170) (actual time=0.072..0.073 rows=11 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 27kB
        Buffers: shared hit=25
        ->  Bitmap Heap Scan on study_product  (cost=60.19..135.24 rows=20 width=170) (actual time=0.055..0.069 rows=11 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%녹차라떼%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text) AND (NOT deleted)))
              Heap Blocks: exact=11
              Buffers: shared hit=25
              ->  BitmapOr  (cost=60.19..60.19 rows=20 width=0) (actual time=0.050..0.050 rows=0 loops=1)
                    Buffers: shared hit=14
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..30.09 rows=10 width=0) (actual time=0.014..0.014 rows=11 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=7
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..30.09 rows=10 width=0) (actual time=0.036..0.036 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=7
Planning:
  Buffers: shared hit=4
Planning Time: 0.052 ms
Execution Time: 0.085 ms
```

## 초콜릿

DB 전체 일치 건수: 3691

```text
Limit  (cost=109.76..109.79 rows=13 width=170) (actual time=6.190..6.193 rows=13 loops=1)
  Buffers: shared hit=2052
  ->  Sort  (cost=109.76..109.81 rows=20 width=170) (actual time=6.190..6.191 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 32kB
        Buffers: shared hit=2052
        ->  Bitmap Heap Scan on study_product  (cost=34.27..109.32 rows=20 width=170) (actual time=0.420..6.005 rows=3691 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%초콜릿%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text) AND (NOT deleted)))
              Heap Blocks: exact=2043
              Buffers: shared hit=2052
              ->  BitmapOr  (cost=34.27..34.27 rows=20 width=0) (actual time=0.255..0.255 rows=0 loops=1)
                    Buffers: shared hit=9
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..17.13 rows=10 width=0) (actual time=0.054..0.054 rows=756 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%초콜릿%'::text)
                          Buffers: shared hit=4
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..17.13 rows=10 width=0) (actual time=0.200..0.200 rows=3477 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%초콜릿%'::text)
                          Buffers: shared hit=5
Planning:
  Buffers: shared hit=4
Planning Time: 0.050 ms
Execution Time: 6.206 ms
```

## 아메리카노

DB 전체 일치 건수: 755

```text
Limit  (cost=161.59..161.62 rows=13 width=170) (actual time=1.428..1.431 rows=13 loops=1)
  Buffers: shared hit=661
  ->  Sort  (cost=161.59..161.64 rows=20 width=170) (actual time=1.427..1.429 rows=13 loops=1)
        Sort Key: id
        Sort Method: top-N heapsort  Memory: 30kB
        Buffers: shared hit=661
        ->  Bitmap Heap Scan on study_product  (cost=86.10..161.15 rows=20 width=170) (actual time=0.226..1.384 rows=755 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%아메리카노%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text) AND (NOT deleted)))
              Heap Blocks: exact=641
              Buffers: shared hit=661
              ->  BitmapOr  (cost=86.10..86.10 rows=20 width=0) (actual time=0.173..0.174 rows=0 loops=1)
                    Buffers: shared hit=20
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..43.05 rows=10 width=0) (actual time=0.097..0.097 rows=340 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%아메리카노%'::text)
                          Buffers: shared hit=10
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..43.05 rows=10 width=0) (actual time=0.075..0.076 rows=613 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%아메리카노%'::text)
                          Buffers: shared hit=10
Planning:
  Buffers: shared hit=4
Planning Time: 0.121 ms
Execution Time: 1.450 ms
```

## 존재하지않는상품검증

DB 전체 일치 건수: 0

```text
Limit  (cost=291.16..291.19 rows=13 width=170) (actual time=0.081..0.082 rows=0 loops=1)
  Buffers: shared hit=50
  ->  Sort  (cost=291.16..291.21 rows=20 width=170) (actual time=0.081..0.082 rows=0 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=50
        ->  Bitmap Heap Scan on study_product  (cost=215.68..290.73 rows=20 width=170) (actual time=0.079..0.079 rows=0 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%존재하지않는상품검증%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text) AND (NOT deleted)))
              Buffers: shared hit=50
              ->  BitmapOr  (cost=215.68..215.68 rows=20 width=0) (actual time=0.078..0.078 rows=0 loops=1)
                    Buffers: shared hit=50
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..107.83 rows=10 width=0) (actual time=0.039..0.039 rows=0 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%존재하지않는상품검증%'::text)
                          Buffers: shared hit=25
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..107.83 rows=10 width=0) (actual time=0.039..0.039 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%존재하지않는상품검증%'::text)
                          Buffers: shared hit=25
Planning:
  Buffers: shared hit=4
Planning Time: 0.078 ms
Execution Time: 0.095 ms
```

