package com.example.searchstudy.search.runner;

import com.example.searchstudy.search.service.ProductIndexService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Profile("index-products") // 일반 서버 실행에서는 전체 색인을 하지 않는다.
@Order(1)
@RequiredArgsConstructor
@Slf4j
public class ProductIndexRunner implements ApplicationRunner {
    private final ProductIndexService productIndexService;

    @Value("${search.index-batch-size:500}")
    private int batchSize;

    @Override
    public void run(ApplicationArguments args) {
        var result = productIndexService.indexAll(batchSize);
        log.info("Indexing completed: processed={}, batches={}, stored={}",
                result.processed(), result.batches(), result.stored());
    }
}
