package com.test.platform.controller;

import com.test.platform.common.Result;
import com.test.platform.entity.TestExecuteRecord;
import com.test.platform.service.ReportService;
import com.test.platform.vo.ExecuteResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 报告管理控制器
 */
@RestController
@RequestMapping("/api/report")
@Tag(name = "报告管理", description = "Allure + ExtentReports 双报告体系")
public class ReportController {

    @Autowired
    private ReportService reportService;

    @GetMapping("/records")
    @Operation(summary = "获取所有执行记录")
    public Result<List<TestExecuteRecord>> listRecords() {
        return Result.success(reportService.listRecords());
    }

    @GetMapping("/record/{batchNo}")
    @Operation(summary = "根据批次号获取执行详情")
    public Result<TestExecuteRecord> getByBatchNo(@Parameter(description = "批次号") @PathVariable String batchNo) {
        return Result.success(reportService.getByBatchNo(batchNo));
    }

    @GetMapping("/record/{batchNo}/full")
    @Operation(summary = "根据批次号获取完整执行结果（含用例详情）")
    public Result<ExecuteResultVO> getFullResult(@Parameter(description = "批次号") @PathVariable String batchNo) {
        ExecuteResultVO result = reportService.getFullResultByBatchNo(batchNo);
        if (result == null) {
            return Result.fail(501, "批次号不存在");
        }
        return Result.success(result);
    }

    @GetMapping("/stats")
    @Operation(summary = "获取执行统计数据（总览）")
    public Result<Map<String, Object>> getStats() {
        return Result.success(reportService.getStats());
    }

    @GetMapping("/allure-path/{batchNo}")
    @Operation(summary = "获取Allure报告路径")
    public Result<String> getAllurePath(@PathVariable String batchNo) {
        return Result.success(reportService.getAllureReportPath(batchNo));
    }

    @GetMapping("/extent-path/{batchNo}")
    @Operation(summary = "获取ExtentReports报告路径")
    public Result<String> getExtentPath(@PathVariable String batchNo) {
        return Result.success(reportService.getExtentReportPath(batchNo));
    }

    @PostMapping("/generate/{batchNo}")
    @Operation(summary = "生成/重新生成报告", description = "根据已有执行数据重新生成Allure结果文件和ExtentReports报告")
    public Result<Map<String, Object>> generateReports(@Parameter(description = "批次号") @PathVariable String batchNo) {
        int allureCount = reportService.generateAllureResults(batchNo);
        String extentPath = reportService.generateExtentReport(batchNo);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("allureResultsDir", reportService.getAllureReportPath(batchNo));
        data.put("allureResultFiles", allureCount);
        data.put("extentReportPath", extentPath);
        data.put("batchNo", batchNo);

        if (allureCount == 0 && extentPath == null) {
            return Result.fail(501, "批次号[" + batchNo + "]不存在或无执行数据");
        }

        return Result.success(data);
    }
}