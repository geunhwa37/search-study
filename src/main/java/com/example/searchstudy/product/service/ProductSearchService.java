package com.example.searchstudy.product.service;

import com.example.searchstudy.product.dto.ProductSearchResponse;
import com.example.searchstudy.product.repository.ProductRepository;

import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductSearchService {
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public ProductSearchResponse searchDatabase(String keyword, String category, int page, int size) {
        // 1. %검색어%로 부분 검색한다. 입력에 있는 %, _는 일반 문자로 취급한다.
        String escaped = keyword.toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        String pattern = "%" + escaped + "%";

        // 2. ID순으로 결과를 나눈다. Slice는 다음 결과 유무를 확인하며 전체 개수는 세지 않는다.
        var pageable = PageRequest.of(page, size, Sort.by("id").ascending());
        var results = productRepository.searchDatabase(pattern, category, pageable);

        // 3. 조회한 Entity를 응답 DTO로 변환한다.
        var items = results.getContent().stream()
                .map(product -> new ProductSearchResponse.Item(product.getId(), product.getName(),
                        product.getDescription(), product.getCategory()))
                .toList();
        return new ProductSearchResponse(items, page, size, results.hasNext());
    }
}
