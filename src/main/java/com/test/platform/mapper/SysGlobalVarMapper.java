package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.SysGlobalVar;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 全局变量表 Mapper
 */
@Mapper
public interface SysGlobalVarMapper extends BaseMapper<SysGlobalVar> {

    @Select("SELECT * FROM sys_global_var WHERE env_code = #{envCode} AND enable_flag = 1 AND is_deleted = 0")
    List<SysGlobalVar> selectByEnvCode(@Param("envCode") String envCode);

    @Select("SELECT * FROM sys_global_var WHERE var_name = #{varName} AND env_code = #{envCode} AND is_deleted = 0")
    SysGlobalVar selectByNameAndEnv(@Param("varName") String varName, @Param("envCode") String envCode);
}