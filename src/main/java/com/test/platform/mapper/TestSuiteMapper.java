package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.TestSuite;
import org.apache.ibatis.annotations.Mapper;

/**
 * 测试套件表 Mapper
 */
@Mapper
public interface TestSuiteMapper extends BaseMapper<TestSuite> {
}