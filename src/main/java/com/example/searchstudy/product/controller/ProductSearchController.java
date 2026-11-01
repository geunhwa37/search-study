package com.example.searchstudy.product.controller;

import com.example.searchstudy.product.dto.ProductSearchResponse;
import com.example.searchstudy.product.service.ProductSearchService;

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
public class ProductSearchController {
    private final ProductSearchService productSearchService;

    // GET /api/products/search/db?keyword=주스&category=음료
    @GetMapping("/db")
    public ProductSearchResponse searchDatabase(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        // 입력값 검증 후 Service에 전달한다. 페이지 번호는 0부터 시작한다.
        keyword = keyword.strip();
        if (keyword.isEmpty() || keyword.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어는 1~200자여야 합니다.");
        }
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page는 0 이상, size는 1~100이어야 합니다.");
        }
        if (category != null) {
            category = category.strip();
            if (category.isEmpty()) {
                category = null;
            } else if (category.length() > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "카테고리는 100자 이하여야 합니다.");
            }
        }
        return productSearchService.searchDatabase(keyword, category, page, size);
    }
}
