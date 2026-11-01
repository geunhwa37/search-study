package com.example.searchstudy.search.controller;

import com.example.searchstudy.search.document.ProductDocument;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// 이 검사에서 만든 고유 ID의 ES 문서만 정리한다. 실제 상품 문서는 변경하지 않는다.
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("init-search")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(20)
class ElasticsearchProductSearchIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ElasticsearchOperations operations;

    private String key;
    private String idPrefix;
    private List<ProductDocument> fixtures = List.of();

    @BeforeEach
    void prepareDocuments() {
        // 숫자·기호 없이 한 영문 토큰이 되도록 구성해 기존 상품과 구분한다.
        key = "zzes" + UUID.randomUUID().toString().replaceAll("[^a-f]", "");
        idPrefix = "api-test-" + UUID.randomUUID();
        fixtures = List.of(
                new ProductDocument(idPrefix + "-1", -100L, key, "상품명 일치", "음료", false),
                new ProductDocument(idPrefix + "-2", -99L, "설명 검색 상품", key, "음료", false),
                new ProductDocument(idPrefix + "-3", -98L, key, "간식", "간식", false),
                new ProductDocument(idPrefix + "-4", -97L, key, "삭제 상품", "음료", true));
        operations.save(fixtures);
        operations.indexOps(ProductDocument.class).refresh();
    }

    @AfterEach
    void removeOnlyTestDocuments() {
        for (var document : fixtures) {
            operations.delete(document.getId(), ProductDocument.class);
        }
        operations.indexOps(ProductDocument.class).refresh();
    }

    @Test
    void searchesMultipleFieldsFiltersDeletedAndCategoryAndBoostsName() throws Exception {
        mvc.perform(get("/api/products/search/es").param("keyword", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[*].id", containsInAnyOrder(-100, -99, -98)));
        mvc.perform(get("/api/products/search/es").param("keyword", key).param("category", "음료"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(-100))
                .andExpect(jsonPath("$.items[1].id").value(-99));
    }

    @Test
    void paginatesWithoutSkippingOrRepeatingResults() throws Exception {
        mvc.perform(get("/api/products/search/es").param("keyword", key)
                        .param("category", "음료").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(-100))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(get("/api/products/search/es").param("keyword", key)
                        .param("category", "음료").param("size", "1").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(-99))
                .andExpect(jsonPath("$.hasNext").value(false));
        mvc.perform(get("/api/products/search/es").param("keyword", key)
                        .param("size", "1").param("page", "9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void normalizesInputAndReturnsEmptyResultForUnknownKeyword() throws Exception {
        mvc.perform(get("/api/products/search/es").param("keyword", " " + key.toUpperCase() + " ")
                        .param("category", " 음료 "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));
        mvc.perform(get("/api/products/search/es").param("keyword", "zzunknown"
                        + UUID.randomUUID().toString().replaceAll("[^a-f]", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void rejectsInvalidInputBeforeSearching() throws Exception {
        mvc.perform(get("/api/products/search/es")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/search/es").param("keyword", key).param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/search/es").param("keyword", key)
                        .param("page", "10000").param("size", "1"))
                .andExpect(status().isBadRequest());
        for (String size : List.of("0", "101", "abc")) {
            mvc.perform(get("/api/products/search/es").param("keyword", key).param("size", size))
                    .andExpect(status().isBadRequest());
        }
    }
    @Test
    void requiresAllTokensAcrossFieldsAndIgnoresParticles() throws Exception {
        var added = List.of(
                new ProductDocument(idPrefix + "-5", -90L, "사과 착즙 주스", "상큼한 음료", key, false),
                new ProductDocument(idPrefix + "-6", -89L, "사과", "착즙 주스", key, false),
                new ProductDocument(idPrefix + "-7", -88L, "사과", "달콤한 과일", key, false),
                new ProductDocument(idPrefix + "-8", -87L, "포도 주스", "상큼한 음료", key, false));
        fixtures = new ArrayList<>(fixtures);
        fixtures.addAll(added); // 성공·실패에 관계없이 AfterEach에서 고유 ID만 정리한다.
        operations.save(added);
        operations.indexOps(ProductDocument.class).refresh();

        var plain = mvc.perform(get("/api/products/search/es")
                        .param("keyword", "사과 주스").param("category", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[*].id", containsInAnyOrder(-90, -89)))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/products/search/es")
                        .param("keyword", "사과 주스를").param("category", key))
                .andExpect(status().isOk())
                .andExpect(content().json(plain));
        mvc.perform(get("/api/products/search/es").param("keyword", "를").param("category", key))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
    }
}
