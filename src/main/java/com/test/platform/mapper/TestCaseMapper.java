package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.TestCase;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 测试用例表 Mapper
 */
@Mapper
public interface TestCaseMapper extends BaseMapper<TestCase> {

    /**
     * 根据套件ID查询用例列表
     */
    @Select("SELECT * FROM test_case WHERE suite_id = #{suiteId} AND enable_flag = 1 AND is_deleted = 0")
    List<TestCase> selectBySuiteId(@Param("suiteId") Long suiteId);

    /**
     * 根据模块名列表查询启用的用例
     */
    @Select("<script>" +
            "SELECT * FROM test_case WHERE enable_flag = 1 AND is_deleted = 0 " +
            "<if test='moduleNames != null and moduleNames.size() > 0'>" +
            "AND module_name IN " +
            "<foreach collection='moduleNames' item='name' open='(' separator=',' close=')'>" +
            "#{name}" +
            "</foreach>" +
            "</if>" +
            "</script>")
    List<TestCase> selectByModuleNames(@Param("moduleNames") List<String> moduleNames);

    /**
     * 根据用例名检查是否存在（去重）
     */
    @Select("SELECT COUNT(*) FROM test_case WHERE case_name = #{caseName} AND is_deleted = 0")
    int countByCaseName(@Param("caseName") String caseName);
}