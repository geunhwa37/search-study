package com.example.searchstudy.search.document;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

// 실제 DB·ES를 사용한다. init-search는 없을 때만 인덱스를 만들며 문서는 넣지 않는다.
@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("init-search")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(20)
class SearchIndexIntegrationTest {
    @Autowired ElasticsearchClient client;
    @Autowired ElasticsearchOperations operations;
    @Autowired ObjectMapper objectMapper;

    @Test
    void connectsToElasticsearch() throws Exception {
        assertThat(client.info().version().number()).isNotBlank();
    }

    @Test
    void createsExpectedMapping() {
        var index = operations.indexOps(ProductDocument.class);
        assertThat(index.exists()).isTrue();
        var properties = objectMapper.valueToTree(index.getMapping()).path("properties");
        assertThat(properties.path("id").path("type").asText()).isEqualTo("keyword");
        assertThat(properties.path("productId").path("type").asText()).isEqualTo("long");
        assertThat(properties.path("name").path("type").asText()).isEqualTo("text");
        assertThat(properties.path("name").path("analyzer").asText()).isEqualTo("korean");
        assertThat(properties.path("description").path("type").asText()).isEqualTo("text");
        assertThat(properties.path("category").path("type").asText()).isEqualTo("keyword");
        assertThat(properties.path("deleted").path("type").asText()).isEqualTo("boolean");
    }

    @Test
    void analyzesKoreanText() throws Exception {
        var result = client.indices().analyze(a -> a
                .index("study-products").analyzer("korean").text("주스를"));
        assertThat(result.tokens().stream().map(token -> token.token()).toList()).contains("주스");
    }
    @Test
    void searchAnalyzerRemovesParticlesAndKeepsContentWords() throws Exception {
        var result = client.indices().analyze(a -> a
                .index("study-products").analyzer("nori").text("사과 주스를"));
        assertThat(result.tokens().stream().map(token -> token.token()).toList())
                .containsExactly("사과", "주스");
        var onlyParticle = client.indices().analyze(a -> a
                .index("study-products").analyzer("nori").text("를"));
        assertThat(onlyParticle.tokens()).isEmpty();
    }
}
