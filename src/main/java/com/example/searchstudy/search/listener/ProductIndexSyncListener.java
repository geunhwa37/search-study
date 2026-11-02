package com.example.searchstudy.search.listener;

import com.example.searchstudy.product.event.ProductChangedEvent;
import com.example.searchstudy.search.service.ProductIndexRetryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductIndexSyncListener {
    private final ProductIndexRetryService retryService;

    // DB 커밋 후에만 실행한다. 일시적 오류는 최대 3회 재시도한다.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProductChanged(ProductChangedEvent event) {
        try {
            retryService.syncWithRetry(event.productId());
        } catch (RuntimeException exception) {
            // 재시도 소진 또는 재시도할 수 없는 오류. DB 커밋은 유지하고 실패 ID를 기록한다.
            log.error("ES sync failed for productId={}; manual retry required", event.productId(), exception);
        }
    }
}
