package com.example.searchstudy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SearchStudyApplication {
    public static void main(String[] args) {
        var application = new SpringApplication(SearchStudyApplication.class);
        var context = application.run(args);
        // 서버 없이 실행하는 색인·재처리 작업은 완료 후 DB·ES 연결을 닫는다.
        if (application.getWebApplicationType() == WebApplicationType.NONE) {
            context.close();
        }
    }
}
