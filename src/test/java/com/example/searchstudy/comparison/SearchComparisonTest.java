package com.example.searchstudy.comparison;

import com.example.searchstudy.product.dto.ProductSearchResponse;
import com.example.searchstudy.product.service.ProductSearchService;
import com.example.searchstudy.search.service.ElasticsearchProductSearchService;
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

    @Test
    void compareSearchResultsOnExistingProducts() throws Exception {
        long count = jdbc.queryForObject("SELECT count(*) FROM study_product WHERE deleted = false", Long.class);
        assertThat(count).as("비교할 상품이 있어야 한다").isPositive();
        var report = new StringBuilder("# 기존 상품 검색 결과 비교\n\n")
                .append("- 삭제 제외 DB 상품 수: ").append(count).append("\n")
                .append("- 조건: 카테고리 제한 없음, 첫 페이지 상위 5건\n")
                .append("- DB: LIKE 부분 검색 + ID순 / ES: Nori 분석 + 상품명 가중치 5 + 관련도순\n")
                .append("- 현재 ES multi_match는 기본 OR 조건이다. 여러 단어 중 일부만 맞아도 검색된다.\n")
                .append("- 결과 수는 전체 건수가 아니라 이번 페이지에 반환된 건수다.\n")
                .append("- 검색 의미와 정렬이 다르므로 이 결과로 속도 우위나 정확도 향상을 단정하지 않는다.\n\n");

        // 단일 단어 → 여러 단어 → 조사 포함 → 복합명사 순서로 관찰한다.
        for (String keyword : List.of("주스", "사과 주스", "주스를", "초콜릿", "초콜릿 과자", "녹차라떼")) {
            var db = databaseSearch.searchDatabase(keyword, null, 0, 5);
            var es = elasticsearchSearch.search(keyword, null, 0, 5);
            report.append("## 검색어: ").append(keyword).append("\n\n");
            appendResults(report, "DB", db);
            appendResults(report, "ES", es);
        }
        Path output = Path.of("build", "reports", "comparison", "search-results.md");
        Files.createDirectories(output.getParent());
        Files.writeString(output, report, StandardCharsets.UTF_8);
        System.out.println("비교 보고서: " + output.toAbsolutePath());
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
