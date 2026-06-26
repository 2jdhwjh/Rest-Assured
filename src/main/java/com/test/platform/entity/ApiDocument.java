package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 接口文档表实体
 */
@Data
@TableName("api_document")
public class ApiDocument {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接口名称 */
    private String apiName;

    /** 接口路径 */
    private String apiPath;

    /** 请求方式(GET/POST/PUT/DELETE) */
    private String requestMethod;

    /** 请求头(JSON格式) */
    private String requestHeaders;

    /** 请求参数(JSON格式) */
    private String requestParams;

    /** 请求体示例(JSON格式) */
    private String requestBody;

    /** 响应体示例(JSON格式) */
    private String responseBody;

    /** 所属模块 */
    private String moduleName;

    /** 接口描述 */
    private String description;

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