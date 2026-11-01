import java.sql.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

class ExplainPreparedSearch {
    public static void main(String[] args) throws Exception {
        String sql = "select p1_0.id,p1_0.category,p1_0.deleted,p1_0.description,p1_0.name from study_product p1_0 where p1_0.deleted=false and (lower(p1_0.name) like ? escape '!' or lower(coalesce(p1_0.description,'')) like ? escape '!') and (? is null or p1_0.category=?) order by p1_0.id fetch first ? rows only";
        var report = new StringBuilder("# 실제 SQL의 JDBC 준비 쿼리 진단\n\n")
                .append("Hibernate SQL 로그에서 확인한 첫 페이지 쿼리와 VARCHAR·INTEGER 바인딩을 사용한다.\n")
                .append("별도 JDBC 연결에서 재현한 진단이며, HTTP 측정 연결 자체의 계획을 수집한 것은 아니다.\n\n```sql\n")
                .append(sql).append("\n```\n\n");
        try (var c = DriverManager.getConnection(System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:15432/peek_pick_db"),
                System.getenv().getOrDefault("DB_USERNAME", "ppdbuser"), System.getenv().getOrDefault("DB_PASSWORD", "local_db_password"));
             var ps = c.prepareStatement(sql); var statement = c.createStatement()) {
            c.setReadOnly(true);
            for (String keyword : List.of("주스", "사과 주스", "주스를", "초콜릿 과자", "녹차라떼", "초콜릿", "아메리카노", "존재하지않는상품검증")) {
                for (int i = 0; i < 20; i++) {
                    ps.setString(1, "%"+keyword+"%"); ps.setString(2, "%"+keyword+"%");
                    ps.setNull(3, Types.VARCHAR); ps.setNull(4, Types.VARCHAR); ps.setInt(5, 13);
                    try(var rows = ps.executeQuery()) {while(rows.next()) { rows.getLong(1); }}
                }
            }
            String name = null;
            try(var rows=statement.executeQuery("SELECT name, generic_plans, custom_plans FROM pg_prepared_statements WHERE statement LIKE 'select p1_0.id%'")) {
                while(rows.next()) {
                    name=rows.getString(1);
                    report.append("준비 쿼리").append(": ").append(name)
                            .append(" / generic_plans=").append(rows.getLong(2)).append(" / custom_plans=").append(rows.getLong(3)).append("\n\n");
                }
            }
            if(name==null || !name.matches("S_[0-9]+")) throw new IllegalStateException("No prepared search query");
            for(String mode: List.of("auto", "force_custom_plan", "force_generic_plan")) {
                statement.execute("SET plan_cache_mode = " + mode);
                report.append("## ").append(mode).append(" — 녹차라떼\n\n```text\n");
                try(var rows=statement.executeQuery("EXPLAIN (ANALYZE, BUFFERS) EXECUTE \"" + name + "\"" + "('%녹차라떼%','%녹차라떼%',NULL,NULL,13)")) {
                    while(rows.next()) report.append(rows.getString(1)).append('\n');
                }
                report.append("```\n\n");
            }
        }
        Path target = Path.of(args[0]);
        Files.writeString(target, report, StandardCharsets.UTF_8);
        System.out.println(report);
    }
}
