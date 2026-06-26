package com.test.platform.config;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.HttpClientConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;

/**
 * Rest-Assured 全局配置
 * 实现：请求全局过滤器、超时配置、默认请求头
 */
@Configuration
public class RestClientConfig {

    @PostConstruct
    public void init() {
        // 设置全局基础配置
        RestAssured.config = io.restassured.config.RestAssuredConfig.config()
                .httpClient(HttpClientConfig.httpClientConfig()
                        .setParam("http.connection.timeout", 30000)
                        .setParam("http.socket.timeout", 30000));

        // 可以在这里设置全局默认请求规范
        RestAssured.requestSpecification = new RequestSpecBuilder()
                .setContentType(ContentType.JSON)
                .addHeader("User-Agent", "AI-Test-Platform/1.0")
                .build();
    }
}
