package com.example.searchstudy.product.controller;

import com.example.searchstudy.product.entity.Product;
import com.example.searchstudy.product.repository.ProductRepository;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.transaction.TransactionalTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 실제 DB를 사용한다. 테스트 상품은 각 검사 후 롤백한다.
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Timeout(20)
@TestExecutionListeners(listeners = {
        DependencyInjectionTestExecutionListener.class, TransactionalTestExecutionListener.class
}, inheritListeners = false)
class ProductSearchIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ProductRepository repository;
    @Autowired JdbcTemplate jdbc;

    private String prefix() {
        return "검색검증_" + UUID.randomUUID();
    }

    @Test
    void searchesNameAndDescriptionAndFiltersCategoryAndDeletedProducts() throws Exception {
        String key = prefix();
        Product nameHit = new Product(key + " 주스", "과일 음료", "음료");
        Product descriptionHit = new Product("설명 검색 상품", key + " 설명", "음료");
        Product snack = new Product(key + " 젤리", "간식", "간식");
        Product deleted = new Product(key + " 삭제", "", "음료");
        repository.saveAllAndFlush(List.of(nameHit, descriptionHit, snack, deleted));
        jdbc.update("UPDATE study_product SET deleted=true WHERE id=?", deleted.getId());

        mvc.perform(get("/api/products/search/db").param("keyword", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].name", containsInAnyOrder(
                        nameHit.getName(), descriptionHit.getName(), snack.getName())));
        mvc.perform(get("/api/products/search/db").param("keyword", key).param("category", "음료"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].name", containsInAnyOrder(
                        nameHit.getName(), descriptionHit.getName())));
        mvc.perform(get("/api/products/search/db").param("keyword", prefix()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void paginatesInIdOrderAndDetectsLastPage() throws Exception {
        String key = prefix();
        Product first = new Product(key + " 첫째", "", "음료");
        Product second = new Product(key + " 둘째", "", "음료");
        Product third = new Product(key + " 셋째", "", "음료");
        repository.saveAllAndFlush(List.of(first, second, third));

        mvc.perform(get("/api/products/search/db").param("keyword", key).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].name").value(first.getName()))
                .andExpect(jsonPath("$.items[1].name").value(second.getName()))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/api/products/search/db").param("keyword", key)
                        .param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value(third.getName()))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void treatsLikeWildcardsAsLiteralCharacters() throws Exception {
        String key = prefix();
        repository.saveAllAndFlush(List.of(
                new Product(key + " 100%", "", "음료"), new Product(key + " 100X", "", "음료"),
                new Product(key + " A_B", "", "음료"), new Product(key + " AXB", "", "음료"),
                new Product(key + " A!B", "", "음료"), new Product(key + " AB", "", "음료")));
        for (String suffix : List.of(" 100%", " A_B", " A!B")) {
            mvc.perform(get("/api/products/search/db").param("keyword", key + suffix))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value(key + suffix));
        }
    }

    @Test
    void ignoresEnglishCaseAndTrimsInput() throws Exception {
        String key = prefix();
        Product product = repository.saveAndFlush(new Product(key + " APPLE", "", "음료"));
        mvc.perform(get("/api/products/search/db").param("keyword", " " + key + " apple ")
                        .param("category", " 음료 "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value(product.getName()));
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        mvc.perform(get("/api/products/search/db")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/search/db").param("keyword", " "))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/search/db").param("keyword", "주스").param("page", "-1"))
                .andExpect(status().isBadRequest());
        for (String size : List.of("0", "101", "abc")) {
            mvc.perform(get("/api/products/search/db").param("keyword", "주스").param("size", size))
                    .andExpect(status().isBadRequest());
        }
    }
}
