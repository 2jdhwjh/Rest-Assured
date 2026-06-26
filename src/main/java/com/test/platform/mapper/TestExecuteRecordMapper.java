package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.TestExecuteRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 测试执行记录表 Mapper
 */
@Mapper
public interface TestExecuteRecordMapper extends BaseMapper<TestExecuteRecord> {

    @Select("SELECT * FROM test_execute_record WHERE batch_no = #{batchNo} AND is_deleted = 0")
    TestExecuteRecord selectByBatchNo(@Param("batchNo") String batchNo);
}