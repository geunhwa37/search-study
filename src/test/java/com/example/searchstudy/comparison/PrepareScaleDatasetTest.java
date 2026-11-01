package com.example.searchstudy.comparison;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;
import com.example.searchstudy.search.document.ProductDocument;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

// 원본 상품은 읽기만 한다. 전용 스키마·인덱스의 실험 데이터만 생성·갱신한다.
@Tag("scalesetup")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(480)
class PrepareScaleDatasetTest {
    private static final String TARGET_INDEX = "study-products-benchmark-100k";
    private static final List<String> KEYWORDS = List.of("주스", "사과 주스", "주스를", "초콜릿 과자",
            "녹차라떼", "초콜릿", "아메리카노", "존재하지않는상품검증");
    // ID 순서는 첫 원본 묶음과 복제 묶음에서 유지한다. 마지막 일부는 고정 해시 순서로 선택한다.
    private static final String GENERATED = """
            WITH source AS (
                SELECT id, name, description, category, deleted,
                       row_number() OVER (ORDER BY md5(id::text), id) AS selection_rank,
                       max(id) OVER () + 1 AS stride
                FROM public.study_product WHERE deleted = false
            )
            SELECT id + replica * stride AS id, name, description, category, deleted
            FROM source CROSS JOIN generate_series(0, 10) AS replica
            WHERE replica < 10 OR selection_rank <= 2930
            """;
    @Autowired JdbcTemplate jdbc;
    @Autowired ElasticsearchOperations operations;
    @Autowired ElasticsearchClient elasticsearch;

    @Test
    void prepareIsolatedDatasetAndRecordDistribution() throws Exception {
        assertThat(operations.getIndexCoordinatesFor(ProductDocument.class).getIndexName()).isEqualTo(TARGET_INDEX);
        long sourceCount = jdbc.queryForObject("SELECT count(*) FROM public.study_product WHERE deleted = false", Long.class);
        assertThat(sourceCount).isEqualTo(9707);
        String originalFingerprint = fingerprint("public");
        long originalEsCount = elasticsearch.count(c -> c.index("study-products")).count();
        assertThat(originalEsCount).isEqualTo(9707);
        jdbc.execute("CREATE SCHEMA IF NOT EXISTS benchmark_100k");
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS benchmark_100k.study_product (
                    id bigint PRIMARY KEY, name varchar(255) NOT NULL,
                    description text, category varchar(100) NOT NULL, deleted boolean NOT NULL
                )
                """);
        Long existing = jdbc.queryForObject("SELECT count(*) FROM benchmark_100k.study_product", Long.class);
        assertThat(existing).isIn(0L, 100000L);
        if (existing == 0) {
            jdbc.update("INSERT INTO benchmark_100k.study_product (id, name, description, category, deleted) " + GENERATED);
        }
        String generatedFingerprint = jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM (" + GENERATED + ") p", String.class);
        assertThat(fingerprint("benchmark_100k")).as("정해둔 생성 방식과 실제 데이터 일치").isEqualTo(generatedFingerprint);
        jdbc.execute("ANALYZE benchmark_100k.study_product");
        var index = operations.indexOps(ProductDocument.class);
        if (!index.exists()) assertThat(index.createWithMapping()).isTrue();
        long lastId = 0, processed = 0;
        while (true) {
            var documents = jdbc.query("SELECT id, name, description, category, deleted FROM benchmark_100k.study_product WHERE id > ? ORDER BY id LIMIT 500",
                    (row, number) -> new ProductDocument(row.getString("id"), row.getLong("id"), row.getString("name"),
                            row.getString("description"), row.getString("category"), row.getBoolean("deleted")), lastId);
            if (documents.isEmpty()) break;
            operations.save(documents);
            processed += documents.size();
            lastId = documents.get(documents.size() - 1).getProductId();
            if (processed % 10000 == 0) System.out.println("Scale dataset indexed: " + processed);
        }
        index.refresh();
        assertThat(processed).isEqualTo(100000);
        assertThat(elasticsearch.count(c -> c.index(TARGET_INDEX)).count()).isEqualTo(100000);
        assertThat(fingerprint("public")).isEqualTo(originalFingerprint);
        assertThat(elasticsearch.count(c -> c.index("study-products")).count()).isEqualTo(originalEsCount);
        var report = new StringBuilder("# 10만 개 실험 데이터 생성·검증\n\n")
                .append("- 원본: public.study_product / study-products, 각 9,707개\n")
                .append("- 대상: benchmark_100k.study_product / ").append(TARGET_INDEX).append(", 각 100,000개\n")
                .append("- 원본 전체 10묶음(97,070개) + md5(원본 ID), ID 순서의 앞 2,930개를 1회 추가\n")
                .append("- ID = 원본 ID + 복제 번호 × (원본 최대 ID + 1). 첫 원본 묶음의 ID와 내용·순서를 유지\n")
                .append("- 이름·설명·카테고리를 그대로 복제. 의미상 새로운 상품이 아니며 품질 평가에 사용하지 않음\n")
                .append("- 원본 행 재사용으로 추가한 90,293개가 전체의 90.293%. 실제 텍스트 고유 상품 수가 아님\n")
                .append("- 일치 건수·중복·ID 분포의 영향이 포함되므로 규모만의 순수 효과로 해석하지 않음\n")
                .append("- 원본 DB 지문: ").append(originalFingerprint).append(" (준비 전후 동일)\n")
                .append("- 실험 DB 지문: ").append(generatedFingerprint).append("\n")
                .append("- 원본 ES 문서 수 9,707개 유지. 실험 문서는 같은 매핑·분석기에 500개씩 색인\n\n")
                .append("| 검색어 | 원본 DB 일치 수·비율 | 10만 DB 일치 수·비율 | 원본 ES 일치 수·비율 | 10만 ES 일치 수·비율 |\n")
                .append("| --- | --- | --- | --- | --- |\n");
        for (String keyword : KEYWORDS) {
            String pattern = "%" + keyword + "%";
            String condition = " WHERE deleted = false AND (LOWER(name) LIKE ? ESCAPE '!' OR LOWER(COALESCE(description, '')) LIKE ? ESCAPE '!')";
            Long sourceMatches = jdbc.queryForObject("SELECT count(*) FROM public.study_product" + condition, Long.class, pattern, pattern);
            Long targetMatches = jdbc.queryForObject("SELECT count(*) FROM benchmark_100k.study_product" + condition, Long.class, pattern, pattern);
            report.append("| ").append(keyword).append(" | ").append(fraction(sourceMatches, 9707))
                    .append(" | ").append(fraction(targetMatches, 100000))
                    .append(" | ").append(fraction(esMatches("study-products", keyword), 9707))
                    .append(" | ").append(fraction(esMatches(TARGET_INDEX, keyword), 100000)).append(" |\n");
        }
        Path directory = Path.of("build", "reports", "scale-dataset");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("manifest.md"), report, StandardCharsets.UTF_8);
        Files.writeString(directory.resolve("generation.sql"), GENERATED, StandardCharsets.UTF_8);
    }

    private String fingerprint(String schema) {
        if (!List.of("public", "benchmark_100k").contains(schema)) throw new IllegalArgumentException("Unexpected schema");
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM " + schema + ".study_product p", String.class);
    }

    private long esMatches(String index, String keyword) throws Exception {
        return elasticsearch.count(c -> c.index(index).query(q -> q.bool(b -> b
                .must(m -> m.multiMatch(mm -> mm.query(keyword).fields("name^5", "description")
                        .analyzer("nori").type(TextQueryType.CrossFields).operator(Operator.And)))
                .filter(f -> f.term(t -> t.field("deleted").value(false)))))).count();
    }

    private String fraction(long count, long total) {
        return count + " (" + String.format(java.util.Locale.ROOT, "%.3f", count * 100.0 / total) + "%)";
    }
}
