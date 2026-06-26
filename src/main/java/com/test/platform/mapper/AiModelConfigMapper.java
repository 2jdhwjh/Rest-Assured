package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.AiModelConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * AI模型配置表 Mapper
 */
@Mapper
public interface AiModelConfigMapper extends BaseMapper<AiModelConfig> {

    @Select("SELECT * FROM ai_model_config WHERE model_code = #{modelCode} AND enable_flag = 1 AND is_deleted = 0")
    AiModelConfig selectByModelCode(@Param("modelCode") String modelCode);
}