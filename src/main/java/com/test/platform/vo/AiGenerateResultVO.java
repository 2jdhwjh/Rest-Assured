package com.test.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * AI生成结果视图
 */
@Data
@Schema(description = "AI生成用例结果")
public class AiGenerateResultVO {

    @Schema(description = "总计生成数量")
    private int generatedCount;

    @Schema(description = "成功入库数量")
    private int savedCount;

    @Schema(description = "校验失败数量")
    private int failedCount;

    @Schema(description = "去重跳过数量")
    private int skippedCount;

    @Schema(description = "生成详情")
    private java.util.List<GeneratedCase> cases;

    @Schema(description = "批量生成中的错误信息列表")
    private java.util.List<String> errors;

    @Data
    public static class GeneratedCase {
        private String caseName;
        private String caseType;
        private String priority;
        private String status;
        private String errorMsg;
    }
}