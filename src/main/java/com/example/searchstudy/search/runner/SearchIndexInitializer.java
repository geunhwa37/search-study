package com.example.searchstudy.search.runner;

import com.example.searchstudy.search.document.ProductDocument;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.stereotype.Component;

@Component
@Profile({"init-search", "index-products"})
@Order(0) // 상품을 넣기 전에 인덱스부터 준비한다.
@RequiredArgsConstructor
@Slf4j
public class SearchIndexInitializer implements ApplicationRunner {
    private final ElasticsearchOperations operations;

    @Override
    public void run(ApplicationArguments args) {
        var index = operations.indexOps(ProductDocument.class);
        if (index.exists()) {
            log.info("study-products already exists; keeping its mapping and data");
            return;
        }
        // @Document·@Field의 매핑과 @Setting의 분석기 설정으로 빈 인덱스를 만든다.
        if (!index.createWithMapping()) {
            throw new IllegalStateException("study-products 인덱스를 생성하지 못했습니다.");
        }
        log.info("Created empty study-products index with Korean analysis");
    }
}
