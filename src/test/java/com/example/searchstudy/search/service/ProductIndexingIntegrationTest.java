package com.example.searchstudy.search.service;

import com.example.searchstudy.product.repository.ProductRepository;
import com.example.searchstudy.search.document.ProductDocument;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

// index-products 모드로 한 번 색인한 뒤 재실행한다. 실제 study-products 문서를 갱신한다.
@Tag("indexing")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("index-products")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(90)
class ProductIndexingIntegrationTest {
    @Autowired ProductRepository repository;
    @Autowired ProductIndexService service;
    @Autowired ElasticsearchOperations operations;

    @Test
    void indexesDatabaseProductsAndRerunsWithoutDuplicates() {
        long expected = repository.count();
        assertThat(expected).isPositive();
        assertThat(operations.count(Query.findAll(), ProductDocument.class)).isEqualTo(expected);

        var sample = repository.findAll(PageRequest.of(0, 1, Sort.by("id"))).getContent().get(0);
        var document = operations.get(sample.getId().toString(), ProductDocument.class);
        assertThat(document).isNotNull();
        assertThat(document.getProductId()).isEqualTo(sample.getId());
        assertThat(document.getName()).isEqualTo(sample.getName());
        assertThat(document.getDescription()).isEqualTo(sample.getDescription());
        assertThat(document.getCategory()).isEqualTo(sample.getCategory());
        assertThat(document.isDeleted()).isEqualTo(sample.isDeleted());

        var rerun = service.indexAll(500);
        assertThat(rerun.processed()).isEqualTo(expected);
        assertThat(rerun.batches()).isEqualTo((int) ((expected + 499) / 500));
        assertThat(rerun.stored()).isEqualTo(expected);
    }
}
