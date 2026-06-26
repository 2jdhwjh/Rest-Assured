package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.TestExecuteRecord;
import com.test.platform.entity.TestCaseResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用例执行详情表 Mapper
 */
@Mapper
public interface TestCaseResultMapper extends BaseMapper<TestCaseResult> {

    /**
     * 根据批次号查询执行详情
     */
    @Select("SELECT * FROM test_case_result WHERE batch_no = #{batchNo} AND is_deleted = 0 ORDER BY id")
    List<TestCaseResult> selectByBatchNo(@Param("batchNo") String batchNo);
}