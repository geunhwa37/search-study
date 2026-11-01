package com.example.searchstudy.search.service;

import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;
import com.example.searchstudy.product.dto.ProductSearchResponse;
import com.example.searchstudy.search.document.ProductDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ElasticsearchProductSearchService {
    public static final int RESULT_WINDOW = 10_000;
    private final ElasticsearchOperations operations;

    public ProductSearchResponse search(String keyword, String category, int page, int size) {
        long offset = (long) page * size;
        int fetchSize = (int) Math.min(size + 1L, RESULT_WINDOW - offset);

        // 1. 상품명·설명 검색 + 삭제 제외 + 선택 카테고리 필터.
        NativeQuery query = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> {
                    // 검색 시 nori 품사 필터로 조사를 제외하고, 두 필드 전체에서 모든 토큰을 요구한다.
                    b.must(m -> m.multiMatch(mm -> mm.query(keyword)
                            .fields("name^5", "description")
                            .analyzer("nori").type(TextQueryType.CrossFields).operator(Operator.And)));
                    b.filter(f -> f.term(t -> t.field("deleted").value(false)));
                    if (category != null) {
                        b.filter(f -> f.term(t -> t.field("category").value(category)));
                    }
                    return b;
                }))
                // 2. 관련도순, 동점이면 숫자 상품 ID순. 한 건 더 읽어 다음 페이지를 판단한다.
                .withSort(Sort.by(Sort.Order.desc("_score"), Sort.Order.asc("productId")))
                .withPageable(PageRequest.of(page, size))
                .withMaxResults(fetchSize)
                .withTrackTotalHits(false)
                .build();

        var hits = operations.search(query, ProductDocument.class);

        // 3. ES 문서를 DB 검색과 같은 응답 DTO로 바꾼다.
        var items = hits.getSearchHits().stream().limit(size)
                .map(hit -> {
                    var document = hit.getContent();
                    return new ProductSearchResponse.Item(document.getProductId(), document.getName(),
                            document.getDescription(), document.getCategory());
                })
                .toList();
        return new ProductSearchResponse(items, page, size, hits.getSearchHits().size() > size);
    }
}
