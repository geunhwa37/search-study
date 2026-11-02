package com.example.searchstudy.search.listener;

import com.example.searchstudy.product.event.ProductChangedEvent;
import com.example.searchstudy.search.service.ProductIndexService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductIndexSyncListener {
    private final ProductIndexService indexService;

    // 롤백되면 실행하지 않는다. 새 읽기 트랜잭션에서 커밋된 DB 값을 확인한다.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onProductChanged(ProductChangedEvent event) {
        try {
            indexService.syncProduct(event.productId());
        } catch (RuntimeException exception) {
            // DB는 이미 커밋됐다. 실패 ID를 기록하며 현재 자동 재시도는 제공하지 않는다.
            log.error("ES sync failed for productId={}; manual retry required", event.productId(), exception);
        }
    }
}
