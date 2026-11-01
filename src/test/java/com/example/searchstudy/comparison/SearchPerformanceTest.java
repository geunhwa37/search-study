package com.example.searchstudy.comparison;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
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
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

// 실제 HTTP API를 순차 호출한다. 동시 접속 부하·최대 처리량을 재는 검사는 아니다.
@Tag("performance")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(180)
class SearchPerformanceTest {
    private static final int WARMUP = 20;
    private static final int REPETITIONS = 100;
    private static final List<String> KEYWORDS = List.of("주스", "사과 주스", "주스를", "초콜릿 과자", "녹차라떼");
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @Autowired ElasticsearchClient elasticsearch;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).version(HttpClient.Version.HTTP_1_1).build();

    @Test
    void measureSequentialHttpLatency() throws Exception {
        var samples = new ArrayList<Sample>();
        long products = jdbc.queryForObject("SELECT count(*) FROM study_product WHERE deleted = false", Long.class);
        long documents = elasticsearch.count(c -> c.index("study-products")).count();
        assertThat(products).isPositive();
        assertThat(documents).as("색인 문서 수와 상품 수 확인").isEqualTo(products);
        String dbVersion = jdbc.queryForObject("SHOW server_version", String.class);
        String esVersion = elasticsearch.info().version().number();
        var indexes = jdbc.queryForList("SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'study_product' ORDER BY indexname", String.class);
        var report = new StringBuilder("# 로컬 검색 API 응답 시간\n\n")
                .append("- 측정 시작 UTC: ").append(Instant.now()).append("\n")
                .append("- Java: ").append(System.getProperty("java.version"))
                .append(" / OS: ").append(System.getProperty("os.name"))
                .append(" / 논리 프로세서: ").append(Runtime.getRuntime().availableProcessors()).append("\n")
                .append("- PostgreSQL: ").append(dbVersion).append(" / ES: ").append(esVersion).append("\n")
                .append("- 삭제 제외 상품 수: ").append(products).append(" / ES 문서 수: ").append(documents).append("\n")
                .append("- DB 인덱스: ").append(String.join("; ", indexes)).append("\n")
                .append("- 방법: 실제 Tomcat HTTP API, 동일 JVM의 Java HttpClient, 루프백 연결 재사용\n")
                .append("- 조건: 카테고리 없음, page=0, size=12, 동시 요청 1\n")
                .append("- 검색어별·API별 준비 호출 ").append(WARMUP).append("회 후 측정 ")
                .append(REPETITIONS).append("회. 짝수 회 DB→ES, 홀수 회 ES→DB로 순서 교대\n")
                .append("- 시간: 요청 전부터 응답 본문 수신까지. JSON 파싱은 시간에서 제외\n")
                .append("- p50/p95: 성공 요청 지연 시간을 정렬한 nearest-rank 백분위수\n")
                .append("- DB는 LIKE·ID순, ES는 nori·AND·관련도순. 같은 의미의 검색 쿼리 비교가 아님\n")
                .append("- 준비 호출 이후의 단일 로컬 실행이며 캐시 초기화·동시 부하·규모 확대 실험이 아님\n\n")
                .append("| 검색어 | API | 성공/측정 | 반환 건수 범위 | p50(ms) | p95(ms) |\n")
                .append("| --- | --- | --- | --- | --- | --- |\n");

        for (String keyword : KEYWORDS) {
            for (int iteration = 0; iteration < WARMUP; iteration++) {
                for (String api : order(iteration)) {
                    var warm = request(keyword, api, iteration);
                    assertThat(warm.status()).as("준비 호출 %s %s", keyword, api).isEqualTo(200);
                }
            }
            for (int iteration = 0; iteration < REPETITIONS; iteration++) {
                for (String api : order(iteration)) samples.add(request(keyword, api, iteration));
            }
            for (String api : List.of("db", "es")) appendSummary(report, samples, keyword, api);
            System.out.println("측정 완료: " + keyword + " (DB·ES 각각 100회)");
        }
        Path directory = Path.of("build", "reports", "performance");
        Files.createDirectories(directory);
        var csv = new StringBuilder("keyword,api,iteration,status,items,elapsed_ms\n");
        for (var sample : samples) csv.append(sample.keyword()).append(',').append(sample.api()).append(',')
                .append(sample.iteration()).append(',').append(sample.status()).append(',')
                .append(sample.items()).append(',').append(format(sample.ms())).append('\n');
        Files.writeString(directory.resolve("samples.csv"), csv, StandardCharsets.UTF_8);
        Files.writeString(directory.resolve("summary.md"), report, StandardCharsets.UTF_8);
        assertThat(samples).hasSize(KEYWORDS.size() * REPETITIONS * 2);
        assertThat(samples).allMatch(sample -> sample.status() == 200 && sample.items() >= 0);
    }

    private List<String> order(int iteration) {
        return iteration % 2 == 0 ? List.of("db", "es") : List.of("es", "db");
    }

    private Sample request(String keyword, String api, int iteration) throws Exception {
        var uri = URI.create("http://127.0.0.1:" + port + "/api/products/search/" + api
                + "?keyword=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8) + "&page=0&size=12");
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build();
        long start = System.nanoTime();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        double elapsed = (System.nanoTime() - start) / 1_000_000.0;
        var json = mapper.readTree(response.body());
        int items = json.has("items") && json.get("items").isArray() ? json.get("items").size() : -1;
        return new Sample(keyword, api, iteration, response.statusCode(), items, elapsed);
    }

    private void appendSummary(StringBuilder report, List<Sample> samples, String keyword, String api) {
        var selected = samples.stream().filter(s -> s.keyword().equals(keyword) && s.api().equals(api)).toList();
        var successful = selected.stream().filter(s -> s.status() == 200 && s.items() >= 0).toList();
        double[] times = successful.stream().mapToDouble(Sample::ms).sorted().toArray();
        int minItems = successful.stream().mapToInt(Sample::items).min().orElse(0);
        int maxItems = successful.stream().mapToInt(Sample::items).max().orElse(0);
        report.append("| ").append(keyword).append(" | ").append(api).append(" | ")
                .append(successful.size()).append('/').append(selected.size()).append(" | ")
                .append(minItems).append('~').append(maxItems).append(" | ")
                .append(percentile(times, .5)).append(" | ").append(percentile(times, .95)).append(" |\n");
    }

    private String percentile(double[] sorted, double quantile) {
        return sorted.length == 0 ? "측정 실패" : format(sorted[(int) Math.ceil(sorted.length * quantile) - 1]);
    }

    private String format(double value) { return String.format(Locale.ROOT, "%.3f", value); }
    private record Sample(String keyword, String api, int iteration, int status, int items, double ms) {}
}
