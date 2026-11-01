package com.example.searchstudy.product;

import org.springframework.data.jpa.repository.JpaRepository;

// Product를 저장·조회한다. 검색 조건은 다음 단계에서 추가한다.
public interface ProductRepository extends JpaRepository<Product, Long> {
}
