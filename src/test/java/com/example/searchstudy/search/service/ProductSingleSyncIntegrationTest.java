package com.example.searchstudy.search.service;

import com.example.searchstudy.product.entity.Product;
import com.example.searchstudy.product.repository.ProductRepository;
import com.example.searchstudy.search.document.ProductDocument;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.transaction.TransactionalTestExecutionListener;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
@Timeout(20)
@TestExecutionListeners(listeners = {
        DependencyInjectionTestExecutionListener.class, TransactionalTestExecutionListener.class
}, inheritListeners = false)
class ProductSingleSyncIntegrationTest {
    @Autowired ProductIndexService indexService;
    @Autowired ElasticsearchProductSearchService searchService;
    @Autowired ProductRepository repository;
    @Autowired ElasticsearchOperations operations;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    private String ownedDocumentId;

    @AfterEach
    void cleanUpOwnDocument() {
        // DB 변경은 롤백하고, ES에서는 이 테스트가 만든 문서만 제거한다.
        if (ownedDocumentId != null) {
            operations.delete(ownedDocumentId, ProductDocument.class);
            operations.indexOps(ProductDocument.class).refresh();
        }
    }

    @Test
    void createsUpdatesAndHidesLogicallyDeletedProduct() {
        String key = "zzsync" + UUID.randomUUID().toString().replaceAll("[^a-f]", "");
        Product product = repository.saveAndFlush(new Product(key, "before", "test"));
        String id = product.getId().toString();
        assertThat(operations.get(id, ProductDocument.class)).isNull();
        ownedDocumentId = id;

        indexService.syncProduct(product.getId());
        assertThat(operations.get(id, ProductDocument.class).getName()).isEqualTo(key);
        operations.indexOps(ProductDocument.class).refresh();
        assertThat(searchService.search(key, "test", 0, 12).items())
                .extracting(item -> item.id()).containsExactly(product.getId());

        jdbc.update("UPDATE study_product SET name=?, description=? WHERE id=?",
                key + " updated", "after", product.getId());
        entityManager.clear();
        indexService.syncProduct(product.getId());
        ProductDocument updated = operations.get(id, ProductDocument.class);
        assertThat(updated.getId()).isEqualTo(id);
        assertThat(updated.getName()).isEqualTo(key + " updated");
        assertThat(updated.getDescription()).isEqualTo("after");

        jdbc.update("UPDATE study_product SET deleted=true WHERE id=?", product.getId());
        entityManager.clear();
        indexService.syncProduct(product.getId());
        assertThat(operations.get(id, ProductDocument.class).isDeleted()).isTrue();
        operations.indexOps(ProductDocument.class).refresh();
        assertThat(searchService.search(key, "test", 0, 12).items()).isEmpty();
    }

    @Test
    void removesStaleDocumentAndAllowsRepeatedSync() {
        long productId = Long.MAX_VALUE;
        String id = Long.toString(productId);
        assertThat(repository.existsById(productId)).isFalse();
        assertThat(operations.get(id, ProductDocument.class)).isNull();
        ownedDocumentId = id;
        operations.save(new ProductDocument(id, productId, "orphan", "", "test", false));

        indexService.syncProduct(productId);
        assertThat(operations.get(id, ProductDocument.class)).isNull();
        indexService.syncProduct(productId);
        assertThat(operations.get(id, ProductDocument.class)).isNull();
    }
}
