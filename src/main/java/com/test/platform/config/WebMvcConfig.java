package com.test.platform.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置
 */
@Slf4j
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    /**
     * 跨域配置
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * 静态资源映射 - 报告查看
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Allure报告静态资源
        registry.addResourceHandler("/allure/**")
                .addResourceLocations("file:target/allure-results/");
        // ExtentReports静态资源
        registry.addResourceHandler("/extent/**")
                .addResourceLocations("file:target/extent-reports/");
    }
}