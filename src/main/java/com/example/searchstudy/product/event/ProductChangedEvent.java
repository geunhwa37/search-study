package com.example.searchstudy.product.event;

// 상품 데이터 전체 대신 ID를 전달한다. 리스너는 DB의 현재 값을 다시 읽는다.
public record ProductChangedEvent(long productId) {
}
