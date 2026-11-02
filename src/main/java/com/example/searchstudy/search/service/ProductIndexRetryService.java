package com.example.searchstudy.search.service;

import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Slf4j
public class ProductIndexRetryService {
    private static final int MAX_RETRIES = 3;
    private final ProductIndexService indexService;
    private final TransactionTemplate transaction;
    private final long initialDelayMs;

    public ProductIndexRetryService(ProductIndexService indexService, PlatformTransactionManager manager,
            @Value("${search.sync-retry-delay-ms:500}") long initialDelayMs) {
        if (initialDelayMs < 0 || initialDelayMs > 5000) {
            throw new IllegalArgumentException("재시도 초기 간격은 0~5000ms여야 합니다.");
        }
        this.indexService = indexService;
        this.initialDelayMs = initialDelayMs;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transaction.setReadOnly(true);
    }

    public void syncWithRetry(long productId) {
        for (int retry = 0; ; retry++) {
            try {
                // 매 시도마다 새 트랜잭션으로 DB 현재 값을 읽는다. 대기 중에는 연결을 잡지 않는다.
                transaction.executeWithoutResult(status -> indexService.syncProduct(productId));
                return;
            } catch (RuntimeException exception) {
                if (retry >= MAX_RETRIES || !isRetryable(exception)) {
                    throw exception;
                }
                long delayMs = initialDelayMs * (1L << retry);
                log.warn("ES sync retry {}/{}: productId={}, delayMs={}",
                        retry + 1, MAX_RETRIES, productId, delayMs);
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("상품 색인 재시도가 중단되었습니다: " + productId, interrupted);
                }
            }
        }
    }

    private boolean isRetryable(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ElasticsearchException elastic) {
                return elastic.status() == 429 || elastic.status() == 502
                        || elastic.status() == 503 || elastic.status() == 504;
            }
            if (cause instanceof DataAccessResourceFailureException
                    || cause instanceof TransientDataAccessException || cause instanceof IOException) {
                return true;
            }
        }
        return false;
    }
}
