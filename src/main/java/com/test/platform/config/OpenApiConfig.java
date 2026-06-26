package com.test.platform.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * SpringDoc OpenAPI 3.0 配置
 * 自动生成平台接口文档，访问地址 /swagger-ui.html
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI测试平台 API 文档")
                        .version("1.0.0")
                        .description("""
                                ## 🚀 企业级AI驱动自动化测试平台
                                
                                ### 📖 快速上手指南
                                1. **AI模型配置** → 先配置豆包/DeepSeek的API Key
                                2. **环境管理** → 配置 dev/test/staging 三套环境
                                3. **接口文档管理** → 上传 Swagger/OpenAPI JSON 导入接口
                                4. **AI用例生成** → 基于接口文档自动生成多场景测试用例
                                5. **测试执行** → 执行测试并查看 Allure/Extent 双报告
                                
                                ### 🔗 相关链接
                                - 平台工作台: [/api-doc](/api-doc)
                                - Swagger UI: [/swagger-ui.html](/swagger-ui.html)
                                """)
                        .contact(new Contact()
                                .name("Test Platform Team")
                                .email("test@example.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("本地开发环境"),
                        new Server().url("http://test-server:8080").description("测试环境")
                ));
    }
}