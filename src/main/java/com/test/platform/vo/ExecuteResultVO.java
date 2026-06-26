package com.test.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 执行结果视图
 */
@Data
@Schema(description = "执行结果")
public class ExecuteResultVO {

    @Schema(description = "批次号")
    private String batchNo;

    @Schema(description = "执行环境")
    private String envCode;

    @Schema(description = "总用例数")
    private Integer totalCount;

    @Schema(description = "通过数")
    private Integer passCount;

    @Schema(description = "失败数")
    private Integer failCount;

    @Schema(description = "跳过数")
    private Integer skipCount;

    @Schema(description = "通过率")
    private BigDecimal passRate;

    @Schema(description = "总耗时(毫秒)")
    private Long totalDurationMs;

    @Schema(description = "执行状态")
    private String status;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "用例执行详情列表")
    private List<CaseResultDetail> details;

    @Data
    @Schema(description = "单条用例执行详情")
    public static class CaseResultDetail {
        private Long caseId;
        private String caseName;
        private String status;
        private Long durationMs;
        private String requestUrl;
        private Integer responseStatusCode;
        private String exceptionStack;
    }
}