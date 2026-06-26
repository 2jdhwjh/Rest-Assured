package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 环境配置表实体
 */
@Data
@TableName("sys_env")
public class SysEnv {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 环境标识(dev/test/staging) */
    private String envCode;

    /** 环境名称 */
    private String envName;

    /** 接口Base URL */
    private String baseUrl;

    /** 数据库地址 */
    private String dbHost;

    /** 数据库端口 */
    private Integer dbPort;

    /** 数据库名称 */
    private String dbName;

    /** 数据库用户名 */
    private String dbUsername;

    /** 数据库密码(加密) */
    private String dbPassword;

    /** 环境描述 */
    private String description;

    /** 状态(1-启用 0-禁用) */
    private Integer status;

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