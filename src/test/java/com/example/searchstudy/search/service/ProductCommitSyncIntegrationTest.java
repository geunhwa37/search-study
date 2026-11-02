package com.example.searchstudy.search.service;

import com.example.searchstudy.product.repository.ProductRepository;
import com.example.searchstudy.product.service.ProductCommandService;
import com.example.searchstudy.search.document.ProductDocument;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Timeout(20)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
class ProductCommitSyncIntegrationTest {
    @Autowired ProductCommandService commands;
    @Autowired ProductRepository repository;
    @Autowired ElasticsearchOperations operations;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired JdbcTemplate jdbc;

    private final List<Long> ownedIds = new ArrayList<>();

    @AfterEach
    void cleanUpOwnProducts() {
        for (long id : ownedIds) {
            jdbc.update("DELETE FROM study_product WHERE id=?", id);
            operations.delete(Long.toString(id), ProductDocument.class);
        }
        operations.indexOps(ProductDocument.class).refresh();
    }

    private long createInTransaction() {
        long id = commands.create("zzcommit" + UUID.randomUUID(), "before", "test");
        // DB에서 새로 발급한 ID의 문서가 없는지 확인한 뒤 테스트 소유로 기록한다.
        assertThat(document(id)).isNull();
        ownedIds.add(id);
        return id;
    }

    private ProductDocument document(long id) {
        return operations.get(Long.toString(id), ProductDocument.class);
    }

    @Test
    void synchronizesOnlyAfterCreateUpdateAndDeleteCommit() {
        var tx = new TransactionTemplate(transactionManager);
        long id = tx.execute(status -> createInTransaction());
        assertThat(document(id).getDescription()).isEqualTo("before");

        tx.executeWithoutResult(status -> {
            commands.update(id, "updated", "after", "test");
            // 아직 커밋 전이므로 ES에는 이전 값이 남아 있어야 한다.
            assertThat(document(id).getDescription()).isEqualTo("before");
        });
        assertThat(document(id).getName()).isEqualTo("updated");
        assertThat(document(id).getDescription()).isEqualTo("after");

        tx.executeWithoutResult(status -> {
            commands.delete(id);
            assertThat(document(id).isDeleted()).isFalse();
        });
        assertThat(repository.findById(id).orElseThrow().isDeleted()).isTrue();
        assertThat(document(id).isDeleted()).isTrue();
    }

    @Test
    void doesNotIndexRolledBackCreation() {
        var tx = new TransactionTemplate(transactionManager);
        long id = tx.execute(status -> {
            long createdId = createInTransaction();
            status.setRollbackOnly();
            return createdId;
        });
        assertThat(repository.existsById(id)).isFalse();
        assertThat(document(id)).isNull();
    }

    @Test
    void keepsPreviousDocumentWhenUpdateRollsBack() {
        var tx = new TransactionTemplate(transactionManager);
        long id = tx.execute(status -> createInTransaction());
        tx.executeWithoutResult(status -> {
            commands.update(id, "rolled back", "discarded", "test");
            status.setRollbackOnly();
        });
        assertThat(repository.findById(id).orElseThrow().getDescription()).isEqualTo("before");
        assertThat(document(id).getDescription()).isEqualTo("before");
    }
}
