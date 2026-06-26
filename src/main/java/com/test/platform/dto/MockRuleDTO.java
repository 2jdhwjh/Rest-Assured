package com.test.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.Map;

/**
 * Mock规则DTO
 */
@Data
@Schema(description = "Mock规则配置")
public class MockRuleDTO {

    @Schema(description = "规则ID（修改时必传）")
    private Long id;

    @Schema(description = "Mock路径", example = "/api/external/user")
    @jakarta.validation.constraints.NotBlank
    private String urlPath;

    @Schema(description = "HTTP方法", example = "GET")
    @jakarta.validation.constraints.NotBlank
    private String httpMethod;

    @Schema(description = "响应状态码", example = "200")
    private Integer responseStatus = 200;

    @Schema(description = "响应体(JSON)")
    private String responseBody;

    @Schema(description = "响应头(JSON)")
    private String responseHeaders;

    @Schema(description = "响应延迟(毫秒)", example = "0")
    private Integer delayMs = 0;
}