package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测试执行记录表实体（批次统计）
 */
@Data
@TableName("test_execute_record")
public class TestExecuteRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 批次号(UUID) */
    private String batchNo;

    /** 套件ID */
    private Long suiteId;

    /** 执行环境 */
    private String envCode;

    /** 总用例数 */
    private Integer totalCount;

    /** 通过数 */
    private Integer passCount;

    /** 失败数 */
    private Integer failCount;

    /** 跳过数 */
    private Integer skipCount;

    /** 通过率 */
    private BigDecimal passRate;

    /** 总耗时(毫秒) */
    private Long totalDurationMs;

    /** 执行状态(RUNNING/FINISHED/ABORTED) */
    private String status;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer isDeleted;
}