package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 全局变量表实体
 */
@Data
@TableName("sys_global_var")
public class SysGlobalVar {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 变量名 */
    private String varName;

    /** 变量值 */
    private String varValue;

    /** 所属环境标识 */
    private String envCode;

    /** 变量类型(STRING/NUMBER/JSON) */
    private String varType;

    /** 变量描述 */
    private String description;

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