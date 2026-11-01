package com.example.searchstudy.comparison;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import static org.assertj.core.api.Assertions.assertThat;

// 기존 인덱스를 삭제하지 않고 인덱스 없는 비교용 테이블만 별도로 준비한다.
@Tag("loadsetup")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
class PrepareConcurrentDatasetTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void copySameRowsWithoutSearchIndexes() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM benchmark_100k.study_product", Long.class)).isEqualTo(100000);
        String original = fingerprint("public");
        String source = fingerprint("benchmark_100k");
        jdbc.execute("CREATE SCHEMA IF NOT EXISTS benchmark_load_plain");
        jdbc.execute("CREATE TABLE IF NOT EXISTS benchmark_load_plain.study_product (id bigint PRIMARY KEY, name varchar(255) NOT NULL, description text, category varchar(100) NOT NULL, deleted boolean NOT NULL)");
        long count = jdbc.queryForObject("SELECT count(*) FROM benchmark_load_plain.study_product", Long.class);
        assertThat(count).isIn(0L, 100000L);
        if (count == 0) {
            // 원본 실험 테이블의 물리적 읽기 순서도 최대한 유지한다.
            jdbc.update("INSERT INTO benchmark_load_plain.study_product SELECT id, name, description, category, deleted FROM benchmark_100k.study_product ORDER BY ctid");
        }
        jdbc.execute("ANALYZE benchmark_load_plain.study_product");
        assertThat(fingerprint("benchmark_load_plain")).isEqualTo(source);
        assertThat(fingerprint("benchmark_100k")).isEqualTo(source);
        assertThat(fingerprint("public")).isEqualTo(original);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_indexes WHERE schemaname='benchmark_load_plain' AND tablename='study_product'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_indexes WHERE schemaname='benchmark_100k' AND tablename='study_product' AND indexdef LIKE '%gin_trgm_ops%'", Integer.class)).isEqualTo(2);
    }

    private String fingerprint(String schema) {
        if (!java.util.Set.of("public", "benchmark_100k", "benchmark_load_plain").contains(schema)) throw new IllegalArgumentException();
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM " + schema + ".study_product p", String.class);
    }
}
