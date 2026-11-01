package com.example.searchstudy.search.document;

import com.example.searchstudy.product.entity.Product;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;

// DB의 Product와 별개인 검색용 문서. 인덱스 생성은 init-search 모드에서 명시적으로 수행한다.
@Document(indexName = "#{@environment.getProperty('search.index-name', 'study-products')}", createIndex = false)
@Setting(settingPath = "/elasticsearch/product-settings.json")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ProductDocument {
    @Id
    @Field(type = FieldType.Keyword)
    private String id;

    // 문서 식별자와 별개로 숫자 상품 ID를 보관해 정렬에 사용한다.
    @Field(type = FieldType.Long)
    private Long productId;

    // 색인은 korean을 사용한다. 상품 검색 API는 쿼리에서 nori 검색 분석기를 별도로 지정한다.
    @Field(type = FieldType.Text, analyzer = "korean", searchAnalyzer = "korean")
    private String name;

    @Field(type = FieldType.Text, analyzer = "korean", searchAnalyzer = "korean")
    private String description;

    // 카테고리는 전체 값을 정확히 비교한다.
    @Field(type = FieldType.Keyword)
    private String category;

    @Field(type = FieldType.Boolean)
    private boolean deleted;

    // DB Entity를 ES 문서로 변환한다. 이 메서드 자체는 저장하지 않는다.
    public static ProductDocument fromProduct(Product product) {
        return new ProductDocument(product.getId().toString(), product.getId(),
                product.getName(), product.getDescription(), product.getCategory(), product.isDeleted());
    }
}
