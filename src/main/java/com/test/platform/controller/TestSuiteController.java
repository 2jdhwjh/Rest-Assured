package com.test.platform.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.test.platform.common.Result;
import com.test.platform.entity.TestSuite;
import com.test.platform.mapper.TestSuiteMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 测试套件管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/test-suite")
@Tag(name = "测试套件管理", description = "测试套件CRUD、启用/禁用")
public class TestSuiteController {

    @Autowired
    private TestSuiteMapper testSuiteMapper;

    /**
     * 获取所有测试套件
     */
    @GetMapping
    @Operation(summary = "获取所有测试套件")
    public Result<List<TestSuite>> list(
            @Parameter(description = "环境标识筛选") @RequestParam(required = false) String envCode) {
        LambdaQueryWrapper<TestSuite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(envCode != null && !envCode.isBlank(), TestSuite::getEnvCode, envCode)
                .orderByDesc(TestSuite::getCreateTime);
        return Result.success(testSuiteMapper.selectList(wrapper));
    }

    /**
     * 分页查询测试套件
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询测试套件")
    public Result<Map<String, Object>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键字搜索") @RequestParam(required = false) String keyword) {

        LambdaQueryWrapper<TestSuite> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(keyword != null && !keyword.isBlank(), TestSuite::getSuiteName, keyword)
                .or().like(keyword != null && !keyword.isBlank(), TestSuite::getDescription, keyword)
                .orderByDesc(TestSuite::getCreateTime);

        Page<TestSuite> page = testSuiteMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", page.getTotal());
        result.put("pages", page.getPages());
        result.put("current", page.getCurrent());
        result.put("records", page.getRecords());
        return Result.success(result);
    }

    /**
     * 根据ID查询套件详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询测试套件详情")
    public Result<TestSuite> getById(@Parameter(description = "套件ID") @PathVariable Long id) {
        TestSuite suite = testSuiteMapper.selectById(id);
        if (suite == null) {
            return Result.fail(500, "测试套件不存在");
        }
        return Result.success(suite);
    }

    /**
     * 新增测试套件
     */
    @PostMapping
    @Operation(summary = "新增测试套件")
    public Result<TestSuite> create(@Valid @RequestBody TestSuite suite) {
        testSuiteMapper.insert(suite);
        return Result.success(suite);
    }

    /**
     * 更新测试套件
     */
    @PutMapping
    @Operation(summary = "更新测试套件")
    public Result<TestSuite> update(@RequestBody TestSuite suite) {
        testSuiteMapper.updateById(suite);
        return Result.success(testSuiteMapper.selectById(suite.getId()));
    }

    /**
     * 删除测试套件
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除测试套件（逻辑删除）")
    public Result<Void> delete(@Parameter(description = "套件ID") @PathVariable Long id) {
        testSuiteMapper.deleteById(id);
        return Result.success();
    }

    /**
     * 切换套件启用状态
     */
    @PutMapping("/{id}/toggle")
    @Operation(summary = "切换套件启用/禁用状态")
    public Result<TestSuite> toggleEnable(@Parameter(description = "套件ID") @PathVariable Long id) {
        TestSuite suite = testSuiteMapper.selectById(id);
        if (suite == null) {
            return Result.fail(500, "测试套件不存在");
        }
        suite.setEnableFlag(suite.getEnableFlag() == 1 ? 0 : 1);
        testSuiteMapper.updateById(suite);
        return Result.success(suite);
    }
}
