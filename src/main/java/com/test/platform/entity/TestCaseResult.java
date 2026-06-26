package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用例执行详情表实体
 */
@Data
@TableName("test_case_result")
public class TestCaseResult {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 批次号 */
    private String batchNo;

    /** 执行记录ID */
    private Long executeRecordId;

    /** 用例ID */
    private Long caseId;

    /** 用例名称 */
    private String caseName;

    /** 执行状态(PASS/FAIL/SKIP) */
    private String status;

    /** 实际请求URL */
    private String requestUrl;

    /** 请求方式 */
    private String requestMethod;

    /** 实际请求头 */
    private String requestHeaders;

    /** 实际请求体 */
    private String requestBody;

    /** 响应状态码 */
    private Integer responseStatusCode;

    /** 响应头 */
    private String responseHeaders;

    /** 响应体 */
    private String responseBody;

    /** 异常堆栈 */
    private String exceptionStack;

    /** 断言结果详情 */
    private String assertResults;

    /** 执行耗时(毫秒) */
    private Long durationMs;

    /** 当前重试次数 */
    private Integer retryIndex;

    /** 执行时间 */
    private LocalDateTime executeTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer isDeleted;
}