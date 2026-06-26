package com.test.platform.service;

import com.test.platform.dto.ExecuteRequestDTO;
import com.test.platform.vo.ExecuteResultVO;

/**
 * 自动化测试执行引擎服务接口
 */
public interface TestExecuteService {

    /**
     * 执行测试（单条/批量/套件）
     * @param request 执行请求
     * @return 执行结果
     */
    ExecuteResultVO execute(ExecuteRequestDTO request);

    /**
     * 根据批次号查询执行结果
     */
    ExecuteResultVO getResultByBatchNo(String batchNo);
}