package com.example.searchstudy.product.repository;

import com.example.searchstudy.product.entity.Product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    // 삭제 상품 제외 → 상품명·설명 LIKE 검색 → 선택 카테고리 필터.
    // !는 LIKE의 %, _를 일반 문자로 검색하기 위한 이스케이프 문자다.
    @Query("""
            SELECT p FROM Product p
            WHERE p.deleted = false
              AND (LOWER(p.name) LIKE :pattern ESCAPE '!'
                   OR LOWER(COALESCE(p.description, '')) LIKE :pattern ESCAPE '!')
              AND (:category IS NULL OR p.category = :category)
            """)
    Slice<Product> searchDatabase(@Param("pattern") String pattern,
                                  @Param("category") String category,
                                  Pageable pageable);

    // 직전 상품 ID 다음부터 한 묶음씩 조회한다. 배치마다 읽기 트랜잭션을 끝낸다.
    @Transactional(readOnly = true)
    List<Product> findByIdGreaterThanOrderByIdAsc(Long lastId, Pageable pageable);
}
