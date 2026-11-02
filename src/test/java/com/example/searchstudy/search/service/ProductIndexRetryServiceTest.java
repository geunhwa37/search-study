package com.example.searchstudy.search.service;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Timeout(5)
class ProductIndexRetryServiceTest {
    private final AtomicInteger calls = new AtomicInteger();
    private final RecordingTransactions transactions = new RecordingTransactions();

    private ProductIndexRetryService service(IntConsumer attempt) {
        var indexService = new ProductIndexService(null, null) {
            @Override
            public void syncProduct(long productId) {
                assertThat(productId).isEqualTo(123);
                attempt.accept(calls.incrementAndGet());
            }
        };
        return new ProductIndexRetryService(indexService, transactions, 0);
    }

    @Test
    void recoversFromTransientFailureAndStopsAfterSuccess() {
        service(attempt -> {
            if (attempt < 3) throw new DataAccessResourceFailureException("connection unavailable");
        }).syncWithRetry(123);
        assertThat(calls.get()).isEqualTo(3);
        assertThat(transactions.started).isEqualTo(3);
        assertThat(transactions.rolledBack).isEqualTo(2);
        assertThat(transactions.committed).isEqualTo(1);
    }

    @Test
    void stopsAfterInitialAttemptAndThreeRetries() {
        var failure = new DataAccessResourceFailureException("connection unavailable");
        assertThatThrownBy(() -> service(attempt -> { throw failure; }).syncWithRetry(123))
                .isSameAs(failure);
        assertThat(calls.get()).isEqualTo(4);
        assertThat(transactions.rolledBack).isEqualTo(4);
        assertThat(transactions.committed).isZero();
    }

    @Test
    void doesNotRetryPermanentFailure() {
        var failure = new IllegalArgumentException("invalid product");
        assertThatThrownBy(() -> service(attempt -> { throw failure; }).syncWithRetry(123))
                .isSameAs(failure);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void stopsRetryingWhenThreadIsInterrupted() {
        try {
            Thread.currentThread().interrupt();
            assertThatThrownBy(() -> service(attempt -> {
                throw new DataAccessResourceFailureException("connection unavailable");
            }).syncWithRetry(123)).isInstanceOf(IllegalStateException.class)
                    .hasCauseInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
            assertThat(calls.get()).isEqualTo(1);
        } finally {
            Thread.interrupted();
        }
    }

    private static class RecordingTransactions implements PlatformTransactionManager {
        int started;
        int committed;
        int rolledBack;

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            assertThat(definition.getPropagationBehavior()).isEqualTo(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            assertThat(definition.isReadOnly()).isTrue();
            started++;
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) { committed++; }

        @Override
        public void rollback(TransactionStatus status) { rolledBack++; }
    }
}
