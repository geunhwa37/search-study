package com.example.searchstudy.comparison;

import com.example.searchstudy.product.dto.ProductSearchResponse;
import com.example.searchstudy.product.service.ProductSearchService;
import com.example.searchstudy.search.service.ElasticsearchProductSearchService;
import com.example.searchstudy.search.document.ProductDocument;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

// 실제 데이터를 읽기만 한다. 품질 차이를 관찰하는 실험이며 성능 측정은 아니다.
@Tag("comparison")
@SpringBootTest
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(60)
class SearchComparisonTest {
    @Autowired ProductSearchService databaseSearch;
    @Autowired ElasticsearchProductSearchService elasticsearchSearch;
    @Autowired JdbcTemplate jdbc;
    @Autowired ElasticsearchOperations operations;

    @Test
    void compareSearchResultsOnExistingProducts() throws Exception {
        long count = jdbc.queryForObject("SELECT count(*) FROM study_product WHERE deleted = false", Long.class);
        assertThat(count).as("비교할 상품이 있어야 한다").isPositive();
        var report = new StringBuilder("# 기존 상품 검색 결과 비교\n\n")
                .append("- 삭제 제외 DB 상품 수: ").append(count).append("\n")
                .append("- 조건: 카테고리 제한 없음, 첫 페이지 상위 5건\n")
                .append("- DB: LIKE 부분 검색 + ID순 / ES: Nori 분석 + 상품명 가중치 5 + 관련도순\n")
                .append("- ES 기존 OR: korean + best_fields / ES 기존 AND 후보: korean + cross_fields / 개선 API: nori + cross_fields + AND\n")
                .append("- 개선 API는 검색 시 nori 품사 필터로 조사를 제외하고 두 필드 전체에서 모든 검색 토큰을 요구한다.\n")
                .append("- 결과 수는 전체 건수가 아니라 이번 페이지에 반환된 건수다.\n")
                .append("- 검색 의미와 정렬이 다르므로 이 결과로 속도 우위나 정확도 향상을 단정하지 않는다.\n\n");

        // 단일 단어 → 여러 단어 → 조사 포함 → 복합명사 순서로 관찰한다.
        for (String keyword : List.of("주스", "사과 주스", "주스를", "초콜릿", "초콜릿 과자", "녹차라떼")) {
            var db = databaseSearch.searchDatabase(keyword, null, 0, 5);
            var es = searchWithOriginalAnalysis(keyword, false);
            report.append("## 검색어: ").append(keyword).append("\n\n");
            appendResults(report, "DB", db);
            appendResults(report, "ES 기존 OR", es);
            appendResults(report, "ES 기존 AND 후보 (조사 유지)", searchWithOriginalAnalysis(keyword, true));
            appendResults(report, "ES 개선 API (조사 제외 + AND)", elasticsearchSearch.search(keyword, null, 0, 5));
        }
        Path output = Path.of("build", "reports", "comparison", "improved-results.md");
        Files.createDirectories(output.getParent());
        Files.writeString(output, report, StandardCharsets.UTF_8);
        System.out.println("비교 보고서: " + output.toAbsolutePath());
    }

    @Test
    void collectFiveSearchIntentsForManualReview() throws Exception {
        var cases = List.of(
                new ReviewCase("주스", "바로 마실 수 있는 과일·채소 주스"),
                new ReviewCase("사과 주스", "사과가 들어간 주스 음료"),
                new ReviewCase("주스를", "주스와 같은 결과 및 순위"),
                new ReviewCase("초콜릿 과자", "초콜릿이 들어간 과자. 아이스크림 제외"),
                new ReviewCase("녹차라떼", "녹차 라떼 음료 또는 라떼용 분말. 케이크 제외"));
        var report = new StringBuilder("# 검색 의도별 상위 결과 검토 자료\n\n")
                .append("카테고리 지정 없음, 첫 페이지 상위 5건. 평가 기준은 docs/comparison/quality-review.md.\n")
                .append("앞서 관찰한 검색어를 다시 확인하는 탐색적 검토이며 전체 정확도 측정은 아니다.\n\n");
        for (var review : cases) {
            report.append("## 검색어: ").append(review.keyword())
                    .append("\n\n기대: ").append(review.expectation()).append("\n\n");
            appendResults(report, "DB LIKE·ID순",
                    databaseSearch.searchDatabase(review.keyword(), null, 0, 5));
            appendResults(report, "현재 ES nori·AND·관련도순",
                    elasticsearchSearch.search(review.keyword(), null, 0, 5));
        }
        var plain = elasticsearchSearch.search("주스", null, 0, 5);
        var particle = elasticsearchSearch.search("주스를", null, 0, 5);
        assertThat(particle).as("조사 포함 입력은 같은 상위 결과를 반환해야 한다").isEqualTo(plain);
        Path output = Path.of("build", "reports", "comparison", "quality-review-data.md");
        Files.createDirectories(output.getParent());
        Files.writeString(output, report, StandardCharsets.UTF_8);
        System.out.println("품질 검토 자료: " + output.toAbsolutePath());
    }

    private record ReviewCase(String keyword, String expectation) {}
    // 변경 전 OR·AND 조건을 비교용으로 보존한다. 기존 데이터는 변경하지 않는다.
    private ProductSearchResponse searchWithOriginalAnalysis(String keyword, boolean allTokens) {
        var query = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> b
                        .must(m -> m.multiMatch(mm -> mm.query(keyword)
                                .fields("name^5", "description")
                                .analyzer("korean")
                                .type(allTokens ? TextQueryType.CrossFields : TextQueryType.BestFields)
                                .operator(allTokens ? Operator.And : Operator.Or)))
                        .filter(f -> f.term(t -> t.field("deleted").value(false)))))
                .withSort(Sort.by(Sort.Order.desc("_score"), Sort.Order.asc("productId")))
                .withPageable(PageRequest.of(0, 5))
                .withMaxResults(6)
                .withTrackTotalHits(false)
                .build();
        var hits = operations.search(query, ProductDocument.class).getSearchHits();
        var items = hits.stream().limit(5).map(hit -> {
            var doc = hit.getContent();
            return new ProductSearchResponse.Item(doc.getProductId(), doc.getName(),
                    doc.getDescription(), doc.getCategory());
        }).toList();
        return new ProductSearchResponse(items, 0, 5, hits.size() > 5);
    }

    private void appendResults(StringBuilder report, String source, ProductSearchResponse response) {
        report.append("### ").append(source).append("\n\n")
                .append("반환 ").append(response.items().size()).append("건, 다음 페이지: ")
                .append(response.hasNext()).append("\n\n")
                .append("| 순위 | ID | 상품명 | 카테고리 | 설명 일부 |\n| --- | --- | --- | --- | --- |\n");
        int rank = 1;
        for (var item : response.items()) {
            report.append("| ").append(rank++).append(" | ").append(item.id()).append(" | ")
                    .append(cell(item.name())).append(" | ").append(cell(item.category())).append(" | ").append(cell(item.description())).append(" |\n");
        }
        report.append("\n");
    }

    private String cell(String value) {
        if (value == null) return "";
        String singleLine = value.replaceAll("\\s+", " ").replace("|", "\\|");
        return singleLine.length() > 120 ? singleLine.substring(0, 120) + "…" : singleLine;
    }
}
