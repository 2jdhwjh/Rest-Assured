package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.SysEnv;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 环境配置表 Mapper
 */
@Mapper
public interface SysEnvMapper extends BaseMapper<SysEnv> {

    @Select("SELECT * FROM sys_env WHERE env_code = #{envCode} AND status = 1 AND is_deleted = 0")
    SysEnv selectByEnvCode(@Param("envCode") String envCode);
}