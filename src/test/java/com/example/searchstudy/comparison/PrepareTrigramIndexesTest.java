package com.example.searchstudy.comparison;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.ByteArrayResource;
import java.nio.charset.StandardCharsets;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

// 명시적으로 실행할 때만 로컬 상품 테이블에 인덱스를 추가한다. 측정 작업과 분리한다.
@Tag("indexsetup")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(90)
class PrepareTrigramIndexesTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void addIndexesWithoutChangingProducts() throws Exception {
        String schema = jdbc.queryForObject("SELECT current_schema()", String.class);
        assertThat(schema).isIn("public", "benchmark_100k");
        assertThat(schema).isEqualTo(System.getProperty("benchmark.expectedSchema", "public"));
        String original = jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM public.study_product p", String.class);
        String before = fingerprint();
        String sql = new ClassPathResource("sql/add-product-trgm-indexes.sql").getContentAsString(StandardCharsets.UTF_8)
                .replace("public.study_product", schema + ".study_product");
        var populator = new ResourceDatabasePopulator(new ByteArrayResource(sql.getBytes(StandardCharsets.UTF_8)));
        populator.setSqlScriptEncoding("UTF-8");
        populator.execute(jdbc.getDataSource());
        assertThat(fingerprint()).as("인덱스 적용이 상품 값을 바꾸지 않아야 한다").isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM public.study_product p", String.class)).isEqualTo(original);
        var definitions = jdbc.queryForList("SELECT indexdef FROM pg_indexes WHERE schemaname = current_schema() AND tablename = 'study_product' AND indexname IN ('idx_study_product_name_trgm', 'idx_study_product_description_trgm')", String.class);
        assertThat(definitions).hasSize(2).allMatch(definition -> definition.contains("gin_trgm_ops")
                && definition.contains("lower(") && definition.contains("deleted = false"));
    }

    private String fingerprint() {
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM study_product p", String.class);
    }
}
