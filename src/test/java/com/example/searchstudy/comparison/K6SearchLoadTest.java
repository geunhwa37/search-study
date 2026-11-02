package com.example.searchstudy.comparison;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.example.searchstudy.search.document.ProductDocument;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import static org.assertj.core.api.Assertions.assertThat;

// Java는 앱 실행·데이터 보호만 담당한다. 부하 발생과 지표 집계는 외부 k6 프로세스가 수행한다.
@Tag("k6load")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.jpa.hibernate.ddl-auto=validate", "spring.datasource.hikari.maximum-pool-size=20",
        "spring.datasource.hikari.minimum-idle=20", "spring.datasource.hikari.connection-timeout=5000"})
@Import(ConcurrentSearchLoadTest.LoadConnections.class)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class, inheritListeners = false)
@Timeout(360)
class K6SearchLoadTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ElasticsearchOperations operations;
    @Autowired ElasticsearchClient elasticsearch;
    @Autowired ObjectMapper mapper;

    @Test
    void runK6AgainstActualHttpApi() throws Exception {
        String candidate = System.getProperty("k6.candidate", "B");
        assertThat(candidate).isIn("A", "B", "C");
        Path executable = Path.of(System.getProperty("k6.executable", "k6"));
        if (!List.of("k6", "k6.exe").contains(executable.toString())) assertThat(Files.isRegularFile(executable)).as("k6 실행 파일 경로 지정").isTrue();
        String label = System.getProperty("k6.label", "k6-" + candidate + "-" + System.currentTimeMillis());
        assertThat(label).matches("[a-zA-Z0-9-]+");
        Path directory = Path.of("build", "reports", "k6", label).toAbsolutePath();
        assertThat(Files.exists(directory)).isFalse();
        String schema = jdbc.queryForObject("SELECT current_schema()", String.class);
        String mode = jdbc.queryForObject("SHOW plan_cache_mode", String.class);
        assertThat(schema).isEqualTo(candidate.equals("A") ? "benchmark_load_plain" : "benchmark_100k");
        assertThat(mode).isEqualTo(candidate.equals("A") ? "auto" : "force_custom_plan");
        assertThat(operations.getIndexCoordinatesFor(ProductDocument.class).getIndexName()).isEqualTo("study-products-benchmark-100k");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM study_product", Long.class)).isEqualTo(100000);
        assertThat(elasticsearch.count(c -> c.index("study-products-benchmark-100k")).count()).isEqualTo(100000);
        int indexes = jdbc.queryForObject("SELECT count(*) FROM pg_indexes WHERE schemaname=current_schema() AND tablename='study_product' AND indexdef LIKE '%gin_trgm_ops%'", Integer.class);
        assertThat(indexes).isEqualTo(candidate.equals("A") ? 0 : 2);
        String original = fingerprint("public");
        String plain = fingerprint("benchmark_load_plain");
        String indexed = fingerprint("benchmark_100k");
        assertThat(plain).isEqualTo(indexed);
        Files.createDirectories(directory);
        var version = new ProcessBuilder(executable.toString(), "version").redirectErrorStream(true).start();
        String versionText = new String(version.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        assertThat(version.waitFor()).isZero();
        Files.writeString(directory.resolve("k6-version.txt"), versionText, StandardCharsets.UTF_8);
        var report = new StringBuilder("# k6 HTTP 검색 부하: ").append(candidate).append("\n\n")
                .append("- 시작 UTC: ").append(Instant.now()).append("\n")
                .append("- 도구: ").append(versionText).append("\n")
                .append("- DB 스키마: ").append(schema).append(" / plan_cache_mode: ").append(mode).append("\n")
                .append("- 원본 지문: ").append(original).append(" / 실험 데이터 지문: ").append(indexed).append("\n")
                .append("- 데이터 100,000개 / DB·ES 연결 상한 20 / 8개 검색어 순환\n")
                .append("- 단계마다 새 k6 프로세스, constant-vus 1·5·10·20, 준비 3초 + 측정 요청 발행 10초\n")
                .append("- 준비 구간 시작 요청은 제외. 측정 중 시작한 요청의 마지막 완료까지 실제 경과 시간으로 성공 처리량 계산\n")
                .append("- k6 HTTP duration(sending+waiting+receiving). Java의 http.send 전체 시간과 정의가 다름\n")
                .append("- 각 단계 1회 탐색. 같은 PC의 별도 k6 프로세스·앱 JVM. 운영 용량 검증이 아님\n\n")
                .append("| VUs | 측정 요청 | 오류 | 성공 처리량(req/s) | 성공 p50(ms) | 성공 p95(ms) | 전체 p95(ms) |\n")
                .append("| --- | --- | --- | --- | --- | --- | --- |\n");
        for (int vus : List.of(1, 5, 10, 20)) {
            Path target = directory.resolve("vu-" + vus);
            Files.createDirectories(target);
            var builder = new ProcessBuilder(executable.toString(), "run", "--quiet", "--no-usage-report", "load-tests/k6/search.js");
            builder.redirectErrorStream(true).redirectOutput(target.resolve("console.log").toFile());
            builder.environment().put("BASE_URL", "http://127.0.0.1:" + port);
            builder.environment().put("CANDIDATE", candidate);
            builder.environment().put("VUS", Integer.toString(vus));
            builder.environment().put("WARMUP_SECONDS", "3");
            builder.environment().put("DURATION_SECONDS", "10");
            builder.environment().put("REPORT_DIR", target.toString().replace('\\', '/'));
            var process = builder.start();
            if (!process.waitFor(45, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException("k6 실행 시간 초과: " + target);
            }
            assertThat(process.exitValue()).as("k6 콘솔 로그 확인: %s", target).isZero();
            var result = mapper.readTree(Files.readString(target.resolve("result.json")));
            assertThat(result.path("requests").asLong()).isPositive();
            report.append("| ").append(vus).append(" | ").append(result.path("requests").asLong()).append(" | ")
                    .append(result.path("errors").asLong()).append(" | ").append(number(result.path("successRps").asDouble()))
                    .append(" | ").append((result.path("p50").isNumber() ? number(result.path("p50").asDouble()) : "N/A")).append(" | ")
                    .append((result.path("p95").isNumber() ? number(result.path("p95").asDouble()) : "N/A")).append(" | ")
                    .append((result.path("p95All").isNumber() ? number(result.path("p95All").asDouble()) : "N/A")).append(" |\n");
            Files.writeString(directory.resolve("summary.md"), report, StandardCharsets.UTF_8);
            System.out.println("k6 " + candidate + " / VUs " + vus + " completed");
        }
        assertThat(fingerprint("public")).isEqualTo(original);
        assertThat(fingerprint("benchmark_load_plain")).isEqualTo(plain);
        assertThat(fingerprint("benchmark_100k")).isEqualTo(indexed);
        assertThat(elasticsearch.count(c -> c.index("study-products")).count()).isEqualTo(9707);
    }

    private String fingerprint(String schema) {
        if (!java.util.Set.of("public", "benchmark_load_plain", "benchmark_100k").contains(schema)) throw new IllegalArgumentException();
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(p)::text, '' ORDER BY id)) FROM " + schema + ".study_product p", String.class);
    }
    private String number(double value) { return String.format(Locale.ROOT, "%.3f", value); }
}
