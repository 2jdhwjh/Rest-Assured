package com.test.platform.controller;

import com.test.platform.common.Result;
import com.test.platform.dto.MockRuleDTO;
import com.test.platform.service.MockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Mock服务控制器
 */
@RestController
@RequestMapping("/api/mock")
@Tag(name = "Mock服务", description = "基于WireMock的第三方接口Mock管理")
public class MockController {

    @Autowired
    private MockService mockService;

    @GetMapping("/rules")
    @Operation(summary = "获取所有Mock规则")
    public Result<List<MockRuleDTO>> listRules() {
        return Result.success(mockService.listRules());
    }

    @PostMapping("/rule")
    @Operation(summary = "新增Mock规则", description = "支持正常响应/延迟/异常状态码/错误响应体")
    public Result<MockRuleDTO> addRule(@Valid @RequestBody MockRuleDTO rule) {
        return Result.success(mockService.addRule(rule));
    }

    @PutMapping("/rule")
    @Operation(summary = "修改Mock规则")
    public Result<MockRuleDTO> updateRule(@RequestBody MockRuleDTO rule) {
        return Result.success(mockService.updateRule(rule));
    }

    @DeleteMapping("/rule/{id}")
    @Operation(summary = "删除Mock规则")
    public Result<Void> deleteRule(@Parameter(description = "规则ID") @PathVariable Long id) {
        mockService.deleteRule(id);
        return Result.success();
    }

    @DeleteMapping("/rules/reset")
    @Operation(summary = "重置所有Mock规则")
    public Result<Void> resetAll() {
        mockService.resetAll();
        return Result.success();
    }
}