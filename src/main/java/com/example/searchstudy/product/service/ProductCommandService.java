package com.example.searchstudy.product.service;

import com.example.searchstudy.product.entity.Product;
import com.example.searchstudy.product.event.ProductChangedEvent;
import com.example.searchstudy.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductCommandService {
    private final ProductRepository repository;
    private final ApplicationEventPublisher events;

    public long create(String name, String description, String category) {
        validate(name, category);
        Product product = repository.save(new Product(name, description, category));
        // DB 변경과 같은 트랜잭션에서 이벤트를 발행한다. ES 반영은 커밋 후 수행한다.
        events.publishEvent(new ProductChangedEvent(product.getId()));
        return product.getId();
    }

    public void update(long productId, String name, String description, String category) {
        validate(name, category);
        Product product = findActive(productId);
        product.update(name, description, category);
        events.publishEvent(new ProductChangedEvent(productId));
    }

    public void delete(long productId) {
        findActive(productId).markDeleted();
        events.publishEvent(new ProductChangedEvent(productId));
    }

    private Product findActive(long productId) {
        return repository.findById(productId).filter(product -> !product.isDeleted())
                .orElseThrow(() -> new IllegalArgumentException("사용 가능한 상품이 없습니다: " + productId));
    }

    private void validate(String name, String category) {
        if (name == null || name.isBlank() || name.length() > 255
                || category == null || category.isBlank() || category.length() > 100) {
            throw new IllegalArgumentException("상품명(1~255자)과 카테고리(1~100자)가 필요합니다.");
        }
    }
}
