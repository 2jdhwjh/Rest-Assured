package com.test.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 测试用例查询DTO
 */
@Data
@Schema(description = "测试用例查询条件")
public class TestCaseQueryDTO {

    @Schema(description = "页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页大小", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "用例名称(模糊查询)")
    private String caseName;

    @Schema(description = "用例类型")
    private String caseType;

    @Schema(description = "优先级")
    private String priority;

    @Schema(description = "所属模块")
    private String moduleName;

    @Schema(description = "套件ID")
    private Long suiteId;

    @Schema(description = "启用状态")
    private Integer enableFlag;
}