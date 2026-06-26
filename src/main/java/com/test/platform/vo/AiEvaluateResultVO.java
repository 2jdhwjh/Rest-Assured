package com.test.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * AI评估结果VO
 */
@Data
@Schema(description = "AI智能评估结果")
public class AiEvaluateResultVO {

    @Schema(description = "评估批次/接口标识")
    private String targetRef;

    @Schema(description = "总用例数")
    private int totalCount;

    @Schema(description = "AI判定通过数")
    private int aiPassCount;

    @Schema(description = "AI判定失败数")
    private int aiFailCount;

    @Schema(description = "假阳性数（规则PASS但AI判定FAIL）")
    private int falsePositiveCount;

    @Schema(description = "假阴性数（规则FAIL但AI判定PASS）")
    private int falseNegativeCount;

    @Schema(description = "AI综合质量评分(0-100)")
    private int overallQualityScore;

    @Schema(description = "AI改进建议")
    private String suggestions;

    @Schema(description = "逐条评估详情")
    private List<EvalDetail> details;

    @Data
    @Schema(description = "单条用例AI评估详情")
    public static class EvalDetail {
        @Schema(description = "用例序号")
        private int caseIndex;

        @Schema(description = "用例名称")
        private String caseName;

        @Schema(description = "规则引擎判定")
        private String ruleStatus;

        @Schema(description = "AI最终判定: TRUE_PASS/TRUE_FAIL/FALSE_PASS(假阳性)/FALSE_FAIL(假阴性)")
        private String aiStatus;

        @Schema(description = "业务是否正确")
        private Boolean businessCorrect;

        @Schema(description = "是否假阳性")
        private Boolean falsePositive;

        @Schema(description = "是否假阴性")
        private Boolean falseNegative;

        @Schema(description = "质量评分(0-100)")
        private int qualityScore;

        @Schema(description = "AI评语")
        private String comment;
    }
}
