package com.example.searchstudy.comparison;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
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
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import javax.sql.DataSource;
import org.apache.http.impl.nio.client.HttpAsyncClientBuilder;
import org.elasticsearch.client.RestClientBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.elasticsearch.RestClientBuilderCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import com.example.searchstudy.search.document.ProductDocument;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import static org.assertj.core.api.Assertions.assertThat;

// 고정 동시 작업자가 응답을 받으면 다음 요청을 보낸다. 일정한 요청률을 주입하는 실험은 아니다.
@Tag("concurrentload")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.jpa.hibernate.ddl-auto=validate", "spring.datasource.hikari.maximum-pool-size=20",
        "spring.datasource.hikari.minimum-idle=20", "spring.datasource.hikari.connection-timeout=5000"})
@Import(ConcurrentSearchLoadTest.LoadConnections.class)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(300)
class ConcurrentSearchLoadTest {
    private static final List<String> KEYWORDS = List.of("주스", "사과 주스", "주스를", "초콜릿 과자",
            "녹차라떼", "초콜릿", "아메리카노", "존재하지않는상품검증");
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @Autowired DataSource dataSource;
    @Autowired ElasticsearchClient elasticsearch;
    @Autowired ElasticsearchOperations operations;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2)).build();

    @Test
    void measureConcurrentSearch() throws Exception {
        String candidate = System.getProperty("load.candidate", "B");
        assertThat(candidate).isIn("A", "B", "C");
        int seconds = Integer.parseInt(System.getProperty("load.seconds", "10"));
        int warmup = Integer.parseInt(System.getProperty("load.warmup", "3"));
        assertThat(seconds).isBetween(5, 30);
        assertThat(warmup).isBetween(1, 10);
        String label = System.getProperty("load.label", "load-" + candidate + "-" + System.currentTimeMillis());
        assertThat(label).matches("[a-zA-Z0-9-]+");
        Path directory = Path.of("build", "reports", "concurrent-load", label);
        assertThat(Files.exists(directory)).isFalse();
        String schema = jdbc.queryForObject("SELECT current_schema()", String.class);
        assertThat(schema).isEqualTo(candidate.equals("A") ? "benchmark_load_plain" : "benchmark_100k");
        assertThat(operations.getIndexCoordinatesFor(ProductDocument.class).getIndexName()).isEqualTo("study-products-benchmark-100k");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM study_product", Long.class)).isEqualTo(100000);
        assertThat(elasticsearch.count(c -> c.index("study-products-benchmark-100k")).count()).isEqualTo(100000);
        assertThat(elasticsearch.count(c -> c.index("study-products")).count()).isEqualTo(9707);
        String original = fingerprint("public");
        String plain = fingerprint("benchmark_load_plain");
        String indexed = fingerprint("benchmark_100k");
        assertThat(plain).isEqualTo(indexed);
        int indexes = jdbc.queryForObject("SELECT count(*) FROM pg_indexes WHERE schemaname=current_schema() AND tablename='study_product' AND indexdef LIKE '%gin_trgm_ops%'", Integer.class);
        assertThat(indexes).isEqualTo(candidate.equals("A") ? 0 : 2);
        String mode = jdbc.queryForObject("SHOW plan_cache_mode", String.class);
        assertThat(mode).isEqualTo(candidate.equals("A") ? "auto" : "force_custom_plan");
        assertThat(dataSource.unwrap(HikariDataSource.class).getMaximumPoolSize()).isEqualTo(20);
        var requests = new ArrayList<HttpRequest>();
        String api = candidate.equals("C") ? "es" : "db";
        for (String keyword : KEYWORDS) requests.add(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
                + "/api/products/search/" + api + "?keyword=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8)
                + "&page=0&size=12")).timeout(Duration.ofSeconds(10)).GET().build());
        // 경로·검색 결과를 검사한 뒤 부하 측정한다. 이 호출은 통계에서 제외한다.
        var baseline = mapper.readTree(Files.readString(Path.of("docs/comparison/scale-100k/before/db-responses.json")));
        for (int k = 0; k < requests.size(); k++) {
            var response = http.send(requests.get(k), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(response.statusCode()).isEqualTo(200);
            var body = mapper.readTree(response.body());
            assertThat(body.path("items").isArray()).isTrue();
            if (!candidate.equals("C")) assertThat(body).isEqualTo(baseline.get(KEYWORDS.get(k)));
        }
        Files.createDirectories(directory);
        var summary = new StringBuilder("# 동시 검색 탐색 측정: ").append(candidate).append("\n\n")
                .append("- 시작 UTC: ").append(Instant.now()).append("\n")
                .append("- 스키마: ").append(schema).append(" / plan_cache_mode: ").append(mode).append("\n")
                .append("- 데이터: 복제 100,000개 / ES study-products-benchmark-100k\n")
                .append("- DB 최대 연결 20 / ES HTTP 호스트당·총 연결 상한 20 / Tomcat 기본 스레드 설정\n")
                .append("- 최대 동시 요청 1·5·10·20, 준비 ").append(warmup).append("초, 측정 요청 발행 ")
                .append(seconds).append("초, 단계별 1회 탐색\n")
                .append("- 8개 검색어 순환. 작업자별 시작 검색어 분산. page=0·size=12, 카테고리 없음\n")
                .append("- closed-loop: 응답 후 다음 요청. 정해진 초당 요청을 외부에서 계속 주입하지 않음\n")
                .append("- 실제 HTTP. 지연 시간은 본문 수신까지, JSON 파싱 제외. 처리량은 마지막 응답까지 실제 경과 시간 기준\n")
                .append("- 오류=비200·비정상 JSON·클라이언트 예외. timeout을 포함한 원시 요청 기록 보관\n")
                .append("- 성공 요청 p50/p95와 전체 요청 p95를 구분. nearest-rank 기준\n")
                .append("- 동일 PC·같은 JVM의 부하 발생기와 서버. 자원 격리·캐시 초기화 없음\n")
                .append("- CPU: ").append(Runtime.getRuntime().availableProcessors()).append(" logical / Java ")
                .append(System.getProperty("java.version")).append("\n\n")
                .append("| 동시 작업자 | 경과 초 | 요청 | 오류 | 성공 처리량(req/s) | 성공 p50(ms) | 성공 p95(ms) | 전체 p95(ms) | 준비 오류 |\n")
                .append("| --- | --- | --- | --- | --- | --- | --- | --- | --- |\n");
        var csv = new StringBuilder("candidate,concurrency,worker,keyword,status,items,elapsed_ms,error\n");
        var mix = new StringBuilder("candidate,concurrency,keyword,requests,errors\n");
        for (int concurrency : List.of(1, 5, 10, 20)) {
            Window warm = window(requests, concurrency, warmup);
            Window measured = window(requests, concurrency, seconds);
            var successful = measured.samples().stream().filter(Sample::ok).toList();
            long errors = measured.samples().size() - successful.size();
            double[] times = successful.stream().mapToDouble(Sample::ms).sorted().toArray();
            double[] all = measured.samples().stream().mapToDouble(Sample::ms).sorted().toArray();
            summary.append("| ").append(concurrency).append(" | ").append(fmt(measured.seconds())).append(" | ")
                    .append(measured.samples().size()).append(" | ").append(errors).append(" | ")
                    .append(fmt(successful.size() / measured.seconds())).append(" | ")
                    .append(percentile(times, .5)).append(" | ").append(percentile(times, .95)).append(" | ")
                    .append(percentile(all, .95)).append(" | ").append(warm.samples().stream().filter(s -> !s.ok()).count()).append(" |\n");
            for (Sample sample : measured.samples()) csv.append(candidate).append(',').append(concurrency).append(',')
                    .append(sample.worker()).append(',').append(KEYWORDS.get(sample.keyword())).append(',')
                    .append(sample.status()).append(',').append(sample.items()).append(',').append(fmt(sample.ms()))
                    .append(',').append(sample.error()).append('\n');
            for (int k = 0; k < KEYWORDS.size(); k++) {
                final int keyword = k;
                var subset = measured.samples().stream().filter(s -> s.keyword() == keyword).toList();
                mix.append(candidate).append(',').append(concurrency).append(',').append(KEYWORDS.get(k)).append(',')
                        .append(subset.size()).append(',').append(subset.stream().filter(s -> !s.ok()).count()).append('\n');
            }
            Files.writeString(directory.resolve("summary.md"), summary, StandardCharsets.UTF_8);
            Files.writeString(directory.resolve("samples.csv"), csv, StandardCharsets.UTF_8);
            Files.writeString(directory.resolve("keyword-mix.csv"), mix, StandardCharsets.UTF_8);
            System.out.println("Candidate " + candidate + " / concurrency " + concurrency + " / requests " + measured.samples().size() + " / errors " + errors);
        }
        assertThat(fingerprint("public")).isEqualTo(original);
        assertThat(fingerprint("benchmark_load_plain")).isEqualTo(plain);
        assertThat(fingerprint("benchmark_100k")).isEqualTo(indexed);
        assertThat(elasticsearch.count(c -> c.index("study-products")).count()).isEqualTo(9707);
    }

    private Window window(List<HttpRequest> requests, int concurrency, int seconds) throws Exception {
        var executor = Executors.newFixedThreadPool(concurrency);
        var ready = new CountDownLatch(concurrency);
        var go = new CountDownLatch(1);
        var deadline = new AtomicLong();
        var futures = new ArrayList<Future<List<Sample>>>();
        try {
            for (int worker = 0; worker < concurrency; worker++) {
                final int number = worker;
                futures.add(executor.submit(() -> {
                    var samples = new ArrayList<Sample>();
                    ready.countDown(); go.await();
                    int cursor = number;
                    while (System.nanoTime() < deadline.get()) {
                        int keyword = cursor++ % requests.size();
                        long start = System.nanoTime();
                        int status = 0, items = -1;
                        String error = "";
                        double elapsed;
                        try {
                            var response = http.send(requests.get(keyword), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                            elapsed = (System.nanoTime() - start) / 1_000_000.0;
                            status = response.statusCode();
                            var body = mapper.readTree(response.body());
                            if (body.path("items").isArray()) items = body.path("items").size();
                            if (status != 200 || items < 0) error = "InvalidResponse";
                        } catch (Exception failure) {
                            elapsed = (System.nanoTime() - start) / 1_000_000.0;
                            error = failure.getClass().getSimpleName();
                        }
                        samples.add(new Sample(number, keyword, status, items, elapsed, error));
                    }
                    return samples;
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            long start = System.nanoTime();
            deadline.set(start + TimeUnit.SECONDS.toNanos(seconds)); go.countDown();
            var samples = new ArrayList<Sample>();
            for (var future : futures) samples.addAll(future.get(seconds + 20, TimeUnit.SECONDS));
            double elapsed = (System.nanoTime() - start) / 1_000_000_000.0;
            assertThat(samples).isNotEmpty();
            return new Window(samples, elapsed);
        } finally { go.countDown(); executor.shutdownNow(); }
    }

    private String fingerprint(String schema) {
        if (!java.util.Set.of("public", "benchmark_100k", "benchmark_load_plain").contains(schema)) throw new IllegalArgumentException();
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM " + schema + ".study_product p", String.class);
    }
    private String percentile(double[] sorted, double q) { return sorted.length == 0 ? "N/A" : fmt(sorted[(int)Math.ceil(sorted.length * q) - 1]); }
    private String fmt(double value) { return String.format(Locale.ROOT, "%.3f", value); }
    private record Sample(int worker, int keyword, int status, int items, double ms, String error) { boolean ok() { return status == 200 && items >= 0 && error.isEmpty(); } }
    private record Window(List<Sample> samples, double seconds) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class LoadConnections {
        @Bean RestClientBuilderCustomizer loadConnectionLimits() {
            return new RestClientBuilderCustomizer() {
                @Override public void customize(RestClientBuilder builder) {}
                @Override public void customize(HttpAsyncClientBuilder builder) {
                    builder.setMaxConnPerRoute(20).setMaxConnTotal(20);
                }
            };
        }
    }
}
