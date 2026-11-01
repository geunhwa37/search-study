package com.example.searchstudy.comparison;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

// 실제 HTTP API 순차 호출. 인덱스 적용은 별도 작업이며 이 측정은 데이터를 바꾸지 않는다.
@Tag("performance")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(1200)
class SearchPerformanceTest {
    private static final int WARMUP = 20;
    private static final int REPETITIONS = 100;
    private static final List<String> KEYWORDS = List.of("주스", "사과 주스", "주스를", "초콜릿 과자",
            "녹차라떼", "초콜릿", "아메리카노", "존재하지않는상품검증");
    private static final String CONDITION = " WHERE deleted = false AND (LOWER(name) LIKE ? ESCAPE '!'"
            + " OR LOWER(COALESCE(description, '')) LIKE ? ESCAPE '!')";
    @LocalServerPort int port;
    @Value("${search.index-name:study-products}") String indexName;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @Autowired ElasticsearchClient elasticsearch;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).version(HttpClient.Version.HTTP_1_1).build();

    @Test
    void measureSequentialHttpLatency() throws Exception {
        int rounds = Integer.parseInt(System.getProperty("benchmark.rounds", "3"));
        assertThat(rounds).isBetween(1, 10);
        String label = System.getProperty("benchmark.label", "run-" + System.currentTimeMillis());
        assertThat(label).matches("[a-zA-Z0-9-]+");
        Path directory = Path.of("build", "reports", "performance", label);
        assertThat(Files.exists(directory)).as("과거 결과를 덮어쓰지 않는 새 이름 사용").isFalse();
        String schema = jdbc.queryForObject("SELECT current_schema()", String.class);
        String expectedSchema = System.getProperty("benchmark.expectedSchema", "public");
        assertThat(schema).as("측정 대상 스키마 격리").isEqualTo(expectedSchema);
        if (expectedSchema.equals("benchmark_100k")) {
            assertThat(indexName).isEqualTo("study-products-benchmark-100k");
        }
        String originalFingerprint = originalFingerprint();
        long products = jdbc.queryForObject("SELECT count(*) FROM study_product WHERE deleted = false", Long.class);
        long documents = elasticsearch.count(c -> c.index(indexName)).count();
        assertThat(products).isPositive();
        assertThat(documents).as("색인 문서 수와 상품 수 확인").isEqualTo(products);
        var indexes = jdbc.queryForList("SELECT indexdef FROM pg_indexes WHERE schemaname = current_schema() AND tablename = 'study_product' ORDER BY indexname", String.class);
        String expected = System.getProperty("benchmark.expectedTrgmIndexes", "any");
        long trgmCount = indexes.stream().filter(index -> index.contains("gin_trgm_ops")).count();
        if (!expected.equals("any")) assertThat(trgmCount).isEqualTo(Long.parseLong(expected));
        String fingerprint = fingerprint();
        Files.createDirectories(directory);
        savePlans(directory);
        var snapshots = new LinkedHashMap<String, JsonNode>();
        // 비교 대상 첫 페이지의 전체 응답을 남겨 인덱스 전후 결과 동일 여부를 검사한다.
        for (String keyword : KEYWORDS) {
            snapshots.put(keyword, request(keyword, "db", 0, 0).body());
        }
        Files.writeString(directory.resolve("db-responses.json"), mapper.writerWithDefaultPrettyPrinter()
                .writeValueAsString(snapshots), StandardCharsets.UTF_8);
        String baseline = System.getProperty("benchmark.baseline", "");
        if (!baseline.isBlank()) {
            var original = mapper.readTree(Files.readString(Path.of(baseline).resolve("db-responses.json")));
            assertThat(mapper.<JsonNode>valueToTree(snapshots)).as("DB 인덱스 전후 첫 페이지 응답 동일")
                    .isEqualTo(original);
        }
        String dbVersion = jdbc.queryForObject("SHOW server_version", String.class);
        String esVersion = elasticsearch.info().version().number();
        var report = new StringBuilder("# 로컬 HTTP 반복 측정: ").append(label).append("\n\n")
                .append("- 시작 UTC: ").append(Instant.now()).append("\n")
                .append("- Java: ").append(System.getProperty("java.version"))
                .append(" / OS: ").append(System.getProperty("os.name"))
                .append(" / 논리 프로세서: ").append(Runtime.getRuntime().availableProcessors()).append("\n")
                .append("- PostgreSQL: ").append(dbVersion).append(" / ES: ").append(esVersion).append("\n")
                .append("- DB 스키마: ").append(schema).append(" / ES 인덱스: ").append(indexName).append("\n")
                .append("- 상품 수: ").append(products).append(" / ES 문서 수: ").append(documents).append("\n")
                .append("- DB 데이터 지문: ").append(fingerprint).append("\n")
                .append("- plan_cache_mode: ").append(jdbc.queryForObject("SHOW plan_cache_mode", String.class)).append("\n")
                .append("- DB 인덱스: ").append(String.join("; ", indexes)).append("\n")
                .append("- 기존 응답 비교: ").append(baseline.isBlank() ? "기준 응답 저장" : "기준 응답과 동일 확인").append("\n")
                .append("- 실제 Tomcat HTTP API / 같은 JVM의 HttpClient / 연결 재사용 / 동시 요청 1\n")
                .append("- 카테고리 없음, page=0, size=12, 응답 본문 수신까지 측정(JSON 파싱 제외)\n")
                .append("- 같은 JVM에서 ").append(rounds).append("회차, 검색어·API별 회차마다 준비 20회 후 100회 측정\n")
                .append("- 회차마다 검색어 시작 위치를 바꾸고 DB·ES 호출 순서를 번갈아 배치\n")
                .append("- p50/p95: 성공 요청 시간의 nearest-rank 백분위수. 회차별 수치를 그대로 기록\n")
                .append("- DB는 LIKE·ID순, ES는 nori·AND·관련도순. 검색 의미·반환 수가 다름\n")
                .append("- 캐시 초기화·동시 부하·자원 격리 없음. 인덱스 전후 단계는 시간적으로 분리됨\n\n")
                .append("| 회차 | 검색어 | API | 성공/측정 | 반환 수 | p50(ms) | p95(ms) |\n")
                .append("| --- | --- | --- | --- | --- | --- | --- |\n");
        var samples = new ArrayList<Sample>();
        for (int round = 1; round <= rounds; round++) {
            var keywords = new ArrayList<>(KEYWORDS);
            Collections.rotate(keywords, round - 1);
            for (String keyword : keywords) {
                for (int iteration = 0; iteration < WARMUP; iteration++) {
                    for (String api : order(iteration + round)) {
                        var warm = request(keyword, api, round, iteration);
                        assertThat(warm.status()).as("준비 호출 %s %s", keyword, api).isEqualTo(200);
                        assertThat(warm.items()).isGreaterThanOrEqualTo(0);
                    }
                }
                for (int iteration = 0; iteration < REPETITIONS; iteration++) {
                    for (String api : order(iteration + round)) samples.add(request(keyword, api, round, iteration));
                }
                for (String api : List.of("db", "es")) appendSummary(report, samples, keyword, api, round);
                System.out.println("Round " + round + ": " + keyword + " completed");
            }
            // 진행한 회차의 기록을 즉시 저장해 다음 회차 실패 시에도 근거를 남긴다.
            saveResults(directory, report, samples);
        }
        assertThat(fingerprint()).as("측정 중 DB 상품 데이터가 변하지 않아야 한다").isEqualTo(fingerprint);
        assertThat(originalFingerprint()).as("원본 상품 테이블 보호").isEqualTo(originalFingerprint);
        assertThat(samples).hasSize(rounds * KEYWORDS.size() * REPETITIONS * 2);
        assertThat(samples).allMatch(sample -> sample.status() == 200 && sample.items() >= 0);
    }

    private String originalFingerprint() {
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM public.study_product p", String.class);
    }

    private String fingerprint() {
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM study_product p", String.class);
    }

    private void savePlans(Path directory) throws Exception {
        var plans = new StringBuilder("# DB 실행 계획\n\n실제 API와 같은 검색 조건·정렬·조회 필드·13건 제한(다음 페이지 확인 포함)을 사용한 대표 쿼리다.\n")
                .append("EXPLAIN ANALYZE의 바인딩 실행 계획이며, HTTP 측정 자체의 시간은 아니다.\n\n");
        for (String keyword : KEYWORDS) {
            String pattern = "%" + keyword.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            var lines = jdbc.queryForList("EXPLAIN (ANALYZE, BUFFERS) SELECT id, name, description, category, deleted FROM study_product"
                    + CONDITION + " ORDER BY id LIMIT 13", String.class, pattern, pattern);
            Long matches = jdbc.queryForObject("SELECT count(*) FROM study_product" + CONDITION, Long.class, pattern, pattern);
            plans.append("## ").append(keyword).append("\n\nDB 전체 일치 건수: ").append(matches)
                    .append("\n\n```text\n").append(String.join("\n", lines)).append("\n```\n\n");
        }
        Files.writeString(directory.resolve("query-plans.md"), plans, StandardCharsets.UTF_8);
    }

    private List<String> order(int iteration) {
        return iteration % 2 == 0 ? List.of("db", "es") : List.of("es", "db");
    }

    private Sample request(String keyword, String api, int round, int iteration) throws Exception {
        var uri = URI.create("http://127.0.0.1:" + port + "/api/products/search/" + api
                + "?keyword=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8) + "&page=0&size=12");
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build();
        long start = System.nanoTime();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        double elapsed = (System.nanoTime() - start) / 1_000_000.0;
        var json = mapper.readTree(response.body());
        int items = json.has("items") && json.get("items").isArray() ? json.get("items").size() : -1;
        return new Sample(keyword, api, round, iteration, response.statusCode(), items, elapsed, json);
    }

    private void saveResults(Path directory, StringBuilder report, List<Sample> samples) throws Exception {
        var csv = new StringBuilder("round,keyword,api,iteration,status,items,elapsed_ms\n");
        for (var s : samples) csv.append(s.round()).append(',').append(s.keyword()).append(',').append(s.api()).append(',')
                .append(s.iteration()).append(',').append(s.status()).append(',').append(s.items()).append(',')
                .append(format(s.ms())).append('\n');
        Files.writeString(directory.resolve("samples.csv"), csv, StandardCharsets.UTF_8);
        Files.writeString(directory.resolve("summary.md"), report, StandardCharsets.UTF_8);
    }

    private void appendSummary(StringBuilder report, List<Sample> samples, String keyword, String api, int round) {
        var selected = samples.stream().filter(s -> s.round() == round && s.keyword().equals(keyword) && s.api().equals(api)).toList();
        var successful = selected.stream().filter(s -> s.status() == 200 && s.items() >= 0).toList();
        double[] times = successful.stream().mapToDouble(Sample::ms).sorted().toArray();
        int minItems = successful.stream().mapToInt(Sample::items).min().orElse(0);
        int maxItems = successful.stream().mapToInt(Sample::items).max().orElse(0);
        report.append("| ").append(round).append(" | ").append(keyword).append(" | ").append(api).append(" | ")
                .append(successful.size()).append('/').append(selected.size()).append(" | ")
                .append(minItems).append('~').append(maxItems).append(" | ")
                .append(percentile(times, .5)).append(" | ").append(percentile(times, .95)).append(" |\n");
    }

    private String percentile(double[] sorted, double quantile) {
        return sorted.length == 0 ? "측정 실패" : format(sorted[(int) Math.ceil(sorted.length * quantile) - 1]);
    }

    private String format(double value) { return String.format(Locale.ROOT, "%.3f", value); }
    private record Sample(String keyword, String api, int round, int iteration, int status, int items, double ms, JsonNode body) {}
}
