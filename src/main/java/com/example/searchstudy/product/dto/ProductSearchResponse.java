package com.example.searchstudy.product.dto;

import java.util.List;

// DB Entity를 그대로 노출하지 않고 검색 결과에 필요한 값만 반환한다.
public record ProductSearchResponse(List<Item> items, int page, int size, boolean hasNext) {
    public record Item(Long id, String name, String description, String category) {
    }
}
