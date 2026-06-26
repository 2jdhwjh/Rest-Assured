package com.test.platform.service;

import com.test.platform.entity.TestExecuteRecord;
import com.test.platform.vo.ExecuteResultVO;

import java.util.List;
import java.util.Map;

/**
 * 报告服务接口
 */
public interface ReportService {

    /** 获取执行记录列表 */
    List<TestExecuteRecord> listRecords();

    /** 根据批次号获取执行详情 */
    TestExecuteRecord getByBatchNo(String batchNo);

    /** 根据批次号获取完整执行结果（含用例详情） */
    ExecuteResultVO getFullResultByBatchNo(String batchNo);

    /** 获取执行统计数据 */
    Map<String, Object> getStats();

    /** 获取Allure报告路径 */
    String getAllureReportPath(String batchNo);

    /** 获取ExtentReports报告路径 */
    String getExtentReportPath(String batchNo);

    /**
     * 为指定批次号生成Allure原始结果文件（JSON格式）
     * 输出到 target/allure-results/{batchNo}/ 目录下
     * @return 生成的文件数量
     */
    int generateAllureResults(String batchNo);

    /**
     * 为指定批次号生成ExtentReports HTML报告
     * 输出到 target/extent-reports/report-{batchNo}.html
     * @return 报告文件路径
     */
    String generateExtentReport(String batchNo);

    /**
     * 同时生成Allure结果和ExtentReports报告
     */
    void generateReports(String batchNo);
}