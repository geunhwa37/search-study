package com.example.searchstudy.product.runner;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("seed") // seed 모드에서만 초기 데이터를 넣는다.
@RequiredArgsConstructor
@Slf4j
public class ProductSeedRunner implements ApplicationRunner {
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // 1. 기존 데이터의 같은 상품 ID끼리 연결해 새 단일 상품 테이블에 복사한다.
        // 같은 ID가 있으면 건너뛰므로 재실행해도 중복되지 않는다.
        int inserted = jdbcTemplate.update("""
                INSERT INTO study_product (id, name, description, category, deleted)
                SELECT b.product_id, k.name, k.description,
                       COALESCE(k.category, '미분류'), COALESCE(b.is_delete, false)
                FROM tbl_product_base b
                JOIN tbl_product_ko k ON k.product_id = b.product_id
                ON CONFLICT (id) DO NOTHING
                """);

        // 2. 이후 새 상품의 자동 생성 ID가 복사한 ID와 충돌하지 않도록 맞춘다.
        jdbcTemplate.queryForObject("""
                SELECT setval(pg_get_serial_sequence('study_product', 'id'),
                              COALESCE((SELECT MAX(id) FROM study_product), 0) + 1, false)
                """, Long.class);

        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM study_product", Long.class);
        log.info("한국어 상품 {}개 추가, 현재 총 {}개", inserted, total);
    }
}
