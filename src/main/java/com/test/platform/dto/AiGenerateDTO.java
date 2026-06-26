package com.test.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * AI生成用例请求DTO
 */
@Data
@Schema(description = "AI生成用例请求")
public class AiGenerateDTO {

    @NotNull(message = "接口文档ID不能为空")
    @Schema(description = "接口文档ID", example = "1")
    private Long apiDocId;

    @Schema(description = "指定AI模型，默认doubao", example = "doubao")
    private String modelCode;

    @Schema(description = "生成用例数量", example = "5")
    private Integer count = 5;

    @Schema(description = "是否覆盖重复用例", example = "false")
    private Boolean overwrite = false;
}