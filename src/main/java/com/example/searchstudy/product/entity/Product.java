package com.example.searchstudy.product.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "study_product") // 기존 상품 데이터와 구분하는 학습용 테이블
@Getter
@NoArgsConstructor
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false, length = 100)
    private String category;

    // 논리 삭제된 상품은 검색에서 제외한다.
    @Column(nullable = false)
    private boolean deleted;

    public void update(String name, String description, String category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    public void markDeleted() {
        this.deleted = true;
    }

    public Product(String name, String description, String category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }
}
