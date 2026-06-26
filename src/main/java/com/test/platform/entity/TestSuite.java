package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 测试套件表实体
 */
@Data
@TableName("test_suite")
public class TestSuite {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 套件名称 */
    private String suiteName;

    /** 套件描述 */
    private String description;

    /** 执行环境(dev/test/staging) */
    private String envCode;

    /** 定时执行Cron表达式 */
    private String cronExpression;

    /** 启用标识 */
    private Integer enableFlag;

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