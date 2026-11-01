package com.example.searchstudy.search.controller;

import com.example.searchstudy.product.dto.ProductSearchResponse;
import com.example.searchstudy.search.service.ElasticsearchProductSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/products/search")
@RequiredArgsConstructor
public class ElasticsearchProductSearchController {
    private final ElasticsearchProductSearchService searchService;

    // GET /api/products/search/es?keyword=주스&category=음료
    @GetMapping("/es")
    public ProductSearchResponse search(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        keyword = keyword.strip();
        if (keyword.isEmpty() || keyword.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어는 1~200자여야 합니다.");
        }
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page는 0 이상, size는 1~100이어야 합니다.");
        }
        // from/size 방식은 현재 인덱스의 기본 조회 범위인 1만 건까지만 제공한다.
        if ((long) page * size >= ElasticsearchProductSearchService.RESULT_WINDOW) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 범위는 처음 10,000건 이내여야 합니다.");
        }
        if (category != null) {
            category = category.strip();
            if (category.isEmpty()) {
                category = null;
            } else if (category.length() > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "카테고리는 100자 이하여야 합니다.");
            }
        }
        return searchService.search(keyword, category, page, size);
    }
}
