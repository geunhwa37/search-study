package com.example.searchstudy.search.service;

import com.example.searchstudy.product.repository.ProductRepository;
import com.example.searchstudy.search.document.ProductDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductIndexService {
    private final ProductRepository productRepository;
    private final ElasticsearchOperations operations;

    // DB 커밋 후 호출할 단건 동기화 기능. 아직 자동 호출하는 코드는 연결하지 않았다.
    public void syncProduct(long productId) {
        if (productId < 1) {
            throw new IllegalArgumentException("상품 ID는 양수여야 합니다.");
        }
        if (!operations.indexOps(ProductDocument.class).exists()) {
            throw new IllegalStateException("먼저 검색 인덱스를 준비해야 합니다.");
        }

        var product = productRepository.findById(productId);
        if (product.isPresent()) {
            // 같은 상품 ID로 저장하면 기존 문서를 갱신한다. 논리 삭제 여부도 함께 반영한다.
            operations.save(ProductDocument.fromProduct(product.get()));
        } else {
            // DB에서 물리 삭제된 상품이면 검색용 문서도 제거한다.
            operations.delete(Long.toString(productId), ProductDocument.class);
        }
    }

    public IndexResult indexAll(int batchSize) {
        if (batchSize < 1 || batchSize > 5000) {
            throw new IllegalArgumentException("색인 배치 크기는 1~5000이어야 합니다.");
        }
        var index = operations.indexOps(ProductDocument.class);
        if (!index.exists()) {
            throw new IllegalStateException("먼저 study-products 인덱스를 준비해야 합니다.");
        }

        long lastId = 0;
        long processed = 0;
        int batches = 0;
        while (true) {
            // 1. 마지막 ID 다음부터 한 묶음만 읽는다. 전체 상품을 메모리에 올리지 않는다.
            var products = productRepository.findByIdGreaterThanOrderByIdAsc(lastId, PageRequest.of(0, batchSize));
            if (products.isEmpty()) {
                break;
            }

            // 2. DB 상품을 ES 문서로 바꾼 뒤 한 묶음씩 Bulk 저장한다.
            var documents = products.stream().map(ProductDocument::fromProduct).toList();
            operations.save(documents); // 일부 항목 저장 실패도 예외로 처리되어 작업이 중단된다.

            lastId = products.get(products.size() - 1).getId();
            processed += products.size();
            batches++;
            log.info("Indexed batch {}: {} products processed", batches, processed);
        }

        // 3. 마지막에 한 번 refresh해서 모든 저장 결과를 검색에서 확인할 수 있게 한다.
        index.refresh();
        long stored = operations.count(Query.findAll(), ProductDocument.class);
        return new IndexResult(processed, batches, stored);
    }

    public record IndexResult(long processed, int batches, long stored) {
    }
}
