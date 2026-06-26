package com.test.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 测试执行请求DTO
 */
@Data
@Schema(description = "测试执行请求")
public class ExecuteRequestDTO {

    @Schema(description = "环境标识(dev/test/staging)，不传则使用默认环境", example = "dev")
    private String envCode;

    @Schema(description = "套件ID（批量执行时传入）")
    private Long suiteId;

    @Schema(description = "用例ID列表（指定用例执行时传入）", example = "[1,2,3]")
    private java.util.List<Long> caseIds;

    @Schema(description = "模块名称列表（按模块执行时传入，对应数据库 module_name 字段）", example = "[\"用户认证模块\",\"订单管理模块\"]")
    private java.util.List<String> moduleNames;

    @Schema(description = "执行失败重试次数(覆盖用例配置)", example = "1")
    private Integer retryCount;

    @Schema(description = "执行范围: smoke(仅P0冒烟测试) / full(全量执行)，默认 full", example = "smoke")
    private String scope;
}