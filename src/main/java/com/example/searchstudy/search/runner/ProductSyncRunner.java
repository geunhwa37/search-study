package com.example.searchstudy.search.runner;

import com.example.searchstudy.search.service.ProductIndexService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("sync-product")
@RequiredArgsConstructor
@Slf4j
public class ProductSyncRunner implements ApplicationRunner {
    private final ProductIndexService indexService;

    @Override
    public void run(ApplicationArguments args) {
        var values = args.getOptionValues("product-id");
        if (values == null || values.size() != 1) {
            throw new IllegalArgumentException("--product-id에 재처리할 상품 ID 하나를 지정해야 합니다.");
        }
        long productId;
        try {
            productId = Long.parseLong(values.get(0));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("--product-id는 양수 정수여야 합니다.", exception);
        }
        // 실패하면 예외로 종료한다. 성공 로그는 ES 반영 요청이 성공한 뒤에만 남긴다.
        indexService.syncProduct(productId);
        log.info("Product sync completed: productId={}", productId);
    }
}
