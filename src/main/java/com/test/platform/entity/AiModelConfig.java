package com.test.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * AI模型配置表实体
 */
@Data
@TableName("ai_model_config")
public class AiModelConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 模型标识(doubao/deepseek) */
    private String modelCode;

    /** 模型名称 */
    private String modelName;

    /** API地址 */
    private String apiUrl;

    /** API密钥(加密存储) */
    private String apiKey;

    /** 模型参数(JSON:temperature/max_tokens等) */
    private String modelParams;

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