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
                .append("- ES OR: 현재 API 그대로 / ES AND: cross_fields + operator AND 후보 쿼리\n")
                .append("- AND는 상품명·설명 전체에서 분석된 모든 토큰을 요구한다. API는 아직 변경하지 않는다.\n")
                .append("- 결과 수는 전체 건수가 아니라 이번 페이지에 반환된 건수다.\n")
                .append("- 검색 의미와 정렬이 다르므로 이 결과로 속도 우위나 정확도 향상을 단정하지 않는다.\n\n");

        // 단일 단어 → 여러 단어 → 조사 포함 → 복합명사 순서로 관찰한다.
        for (String keyword : List.of("주스", "사과 주스", "주스를", "초콜릿", "초콜릿 과자", "녹차라떼")) {
            var db = databaseSearch.searchDatabase(keyword, null, 0, 5);
            var es = elasticsearchSearch.search(keyword, null, 0, 5);
            report.append("## 검색어: ").append(keyword).append("\n\n");
            appendResults(report, "DB", db);
            appendResults(report, "ES OR (현재 API)", es);
            appendResults(report, "ES AND (후보)", searchAllTokens(keyword));
        }
        Path output = Path.of("build", "reports", "comparison", "and-results.md");
        Files.createDirectories(output.getParent());
        Files.writeString(output, report, StandardCharsets.UTF_8);
        System.out.println("비교 보고서: " + output.toAbsolutePath());
    }

    // 같은 분석기를 쓰는 두 필드에서 모든 토큰을 찾는다. 한 필드에 전부 있을 필요는 없다.
    private ProductSearchResponse searchAllTokens(String keyword) {
        var query = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> b
                        .must(m -> m.multiMatch(mm -> mm.query(keyword)
                                .fields("name^5", "description")
                                .type(TextQueryType.CrossFields).operator(Operator.And)))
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
                .append("| 순위 | ID | 상품명 | 설명 일부 |\n| --- | --- | --- | --- |\n");
        int rank = 1;
        for (var item : response.items()) {
            report.append("| ").append(rank++).append(" | ").append(item.id()).append(" | ")
                    .append(cell(item.name())).append(" | ").append(cell(item.description())).append(" |\n");
        }
        report.append("\n");
    }

    private String cell(String value) {
        if (value == null) return "";
        String singleLine = value.replaceAll("\\s+", " ").replace("|", "\\|");
        return singleLine.length() > 120 ? singleLine.substring(0, 120) + "…" : singleLine;
    }
}
