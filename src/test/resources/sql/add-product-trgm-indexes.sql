-- 실제 LIKE 쿼리의 표현식과 맞춘다. 원본 상품 값은 수정하지 않는다.
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX IF NOT EXISTS idx_study_product_name_trgm
    ON public.study_product USING gin (LOWER(name) gin_trgm_ops)
    WHERE deleted = false;
CREATE INDEX IF NOT EXISTS idx_study_product_description_trgm
    ON public.study_product USING gin (LOWER(COALESCE(description, '')) gin_trgm_ops)
    WHERE deleted = false;
ANALYZE public.study_product;
