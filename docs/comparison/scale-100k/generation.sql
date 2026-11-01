WITH source AS (
    SELECT id, name, description, category, deleted,
           row_number() OVER (ORDER BY md5(id::text), id) AS selection_rank,
           max(id) OVER () + 1 AS stride
    FROM public.study_product WHERE deleted = false
)
SELECT id + replica * stride AS id, name, description, category, deleted
FROM source CROSS JOIN generate_series(0, 10) AS replica
WHERE replica < 10 OR selection_rank <= 2930
