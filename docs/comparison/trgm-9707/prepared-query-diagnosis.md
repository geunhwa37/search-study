# 실제 SQL의 JDBC 준비 쿼리 진단

Hibernate SQL 로그에서 확인한 첫 페이지 쿼리와 VARCHAR·INTEGER 바인딩을 사용한다.
별도 JDBC 연결에서 재현한 진단이며, HTTP 측정 연결 자체의 계획을 수집한 것은 아니다.

```sql
select p1_0.id,p1_0.category,p1_0.deleted,p1_0.description,p1_0.name from study_product p1_0 where p1_0.deleted=false and (lower(p1_0.name) like ? escape '!' or lower(coalesce(p1_0.description,'')) like ? escape '!') and (? is null or p1_0.category=?) order by p1_0.id fetch first ? rows only
```

준비 쿼리: S_1 / generic_plans=151 / custom_plans=5

## auto — 녹차라떼

```text
Limit  (cost=0.29..179.40 rows=1 width=169) (actual time=24.073..29.299 rows=1 loops=1)
  Buffers: shared hit=5383
  ->  Index Scan using study_product_pkey on study_product p1_0  (cost=0.29..1254.10 rows=7 width=169) (actual time=24.069..29.294 rows=1 loops=1)
        Filter: ((NOT deleted) AND (($3 IS NULL) OR ((category)::text = ($4)::text)) AND ((lower((name)::text) ~~ like_escape(($1)::text, '!'::text)) OR (lower(COALESCE(description, ''::text)) ~~ like_escape(($2)::text, '!'::text))))
        Rows Removed by Filter: 9706
        Buffers: shared hit=5383
Planning Time: 0.015 ms
Execution Time: 29.322 ms
```

## force_custom_plan — 녹차라떼

```text
Limit  (cost=67.60..67.60 rows=2 width=169) (actual time=0.284..0.287 rows=1 loops=1)
  Buffers: shared hit=15
  ->  Sort  (cost=67.60..67.60 rows=2 width=169) (actual time=0.283..0.285 rows=1 loops=1)
        Sort Key: id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=15
        ->  Bitmap Heap Scan on study_product p1_0  (cost=60.09..67.59 rows=2 width=169) (actual time=0.269..0.271 rows=1 loops=1)
              Recheck Cond: (((lower((name)::text) ~~ '%녹차라떼%'::text) AND (NOT deleted)) OR ((lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text) AND (NOT deleted)))
              Heap Blocks: exact=1
              Buffers: shared hit=15
              ->  BitmapOr  (cost=60.09..60.09 rows=2 width=0) (actual time=0.254..0.255 rows=0 loops=1)
                    Buffers: shared hit=14
                    ->  Bitmap Index Scan on idx_study_product_name_trgm  (cost=0.00..25.79 rows=1 width=0) (actual time=0.163..0.163 rows=1 loops=1)
                          Index Cond: (lower((name)::text) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=6
                    ->  Bitmap Index Scan on idx_study_product_description_trgm  (cost=0.00..34.29 rows=1 width=0) (actual time=0.089..0.089 rows=0 loops=1)
                          Index Cond: (lower(COALESCE(description, ''::text)) ~~ '%녹차라떼%'::text)
                          Buffers: shared hit=8
Planning:
  Buffers: shared hit=4
Planning Time: 0.232 ms
Execution Time: 0.555 ms
```

## force_generic_plan — 녹차라떼

```text
Limit  (cost=0.29..179.40 rows=1 width=169) (actual time=23.920..29.016 rows=1 loops=1)
  Buffers: shared hit=5383
  ->  Index Scan using study_product_pkey on study_product p1_0  (cost=0.29..1254.10 rows=7 width=169) (actual time=23.918..29.013 rows=1 loops=1)
        Filter: ((NOT deleted) AND (($3 IS NULL) OR ((category)::text = ($4)::text)) AND ((lower((name)::text) ~~ like_escape(($1)::text, '!'::text)) OR (lower(COALESCE(description, ''::text)) ~~ like_escape(($2)::text, '!'::text))))
        Rows Removed by Filter: 9706
        Buffers: shared hit=5383
Planning Time: 0.009 ms
Execution Time: 29.033 ms
```

