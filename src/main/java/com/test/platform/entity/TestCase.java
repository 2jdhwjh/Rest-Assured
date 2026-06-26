package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 测试用例表实体
 */
@Data
@TableName("test_case")
public class TestCase {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用例名称 */
    private String caseName;

    /** 用例类型(positive/negative/boundary/exception/auth/dependency) */
    private String caseType;

    /** 优先级(P0/P1/P2/P3) */
    private String priority;

    /** 所属模块 */
    private String moduleName;

    /** 标签(逗号分隔) */
    private String tags;

    /** 请求方式 */
    private String requestMethod;

    /** 请求路径(支持${变量名}占位符) */
    private String requestUrl;

    /** 请求头(JSON,支持占位符) */
    private String requestHeaders;

    /** 请求体(JSON,支持占位符) */
    private String requestBody;

    /** 请求参数(JSON,支持占位符) */
    private String requestParams;

    /** 断言规则JSON数组 */
    private String assertRules;

    /** JSON Schema校验模板 */
    private String assertJsonSchema;

    /** 数据库断言SQL */
    private String assertDbSql;

    /** 数据库断言期望值 */
    private String assertDbExpected;

    /** 依赖用例ID */
    private Long dependCaseId;

    /** 从依赖用例响应提取字段的JSONPath */
    private String dependExtractPath;

    /** 注入目标(headers/params/body) */
    private String dependInjectTarget;

    /** 失败重试次数 */
    private Integer retryCount;

    /** 超时时间(毫秒) */
    private Long timeoutMs;

    /** 启用标识 */
    private Integer enableFlag;

    /** 所属套件ID */
    private Long suiteId;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer isDeleted;
}