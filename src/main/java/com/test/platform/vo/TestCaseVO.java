package com.test.platform.vo;

import com.test.platform.entity.TestCase;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 测试用例VO（扩展视图）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "测试用例视图")
public class TestCaseVO extends TestCase {

    @Schema(description = "所属套件名称")
    private String suiteName;

    @Schema(description = "依赖用例名称")
    private String dependCaseName;
}