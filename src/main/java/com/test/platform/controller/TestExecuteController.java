package com.test.platform.controller;

import com.test.platform.common.Result;
import com.test.platform.dto.ExecuteRequestDTO;
import com.test.platform.service.TestExecuteService;
import com.test.platform.vo.ExecuteResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 测试执行控制器
 */
@RestController
@RequestMapping("/api/execute")
@Tag(name = "测试执行引擎", description = "自动化测试执行入口")
public class TestExecuteController {

    @Autowired
    private TestExecuteService testExecuteService;

    /**
     * 触发测试执行
     */
    @PostMapping("/run")
    @Operation(summary = "执行测试", description = "支持单条/批量/套件执行，可指定环境")
    public Result<ExecuteResultVO> execute(@Valid @RequestBody ExecuteRequestDTO request) {
        ExecuteResultVO result = testExecuteService.execute(request);
        return Result.success(result);
    }

    /**
     * 根据批次号查询执行结果
     */
    @GetMapping("/result/{batchNo}")
    @Operation(summary = "查询执行结果", description = "根据批次号查询测试执行结果详情")
    public Result<ExecuteResultVO> getResult(@Parameter(description = "批次号") @PathVariable String batchNo) {
        ExecuteResultVO result = testExecuteService.getResultByBatchNo(batchNo);
        if (result == null) {
            return Result.fail(501, "批次号不存在");
        }
        return Result.success(result);
    }
}