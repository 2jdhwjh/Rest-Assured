package com.test.platform.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.test.platform.common.Result;
import com.test.platform.dto.TestCaseQueryDTO;
import com.test.platform.entity.TestCase;
import com.test.platform.service.TestCaseService;
import com.test.platform.vo.PageVO;
import com.test.platform.vo.TestCaseVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 测试用例管理控制器
 */
@RestController
@RequestMapping("/api/test-case")
@Tag(name = "测试用例管理", description = "测试用例CRUD、Excel导入导出")
public class TestCaseController {

    @Autowired
    private TestCaseService testCaseService;

    /**
     * 条件分页查询
     */
    @PostMapping("/page")
    @Operation(summary = "分页查询用例", description = "支持按类型/优先级/模块/套件筛选")
    public Result<PageVO<TestCaseVO>> page(@RequestBody TestCaseQueryDTO query) {
        Page<TestCaseVO> page = testCaseService.pageQuery(query);
        return Result.success(PageVO.of(page));
    }

    /**
     * 根据ID查询
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询用例详情")
    public Result<TestCaseVO> getById(@Parameter(description = "用例ID") @PathVariable Long id) {
        TestCaseVO vo = testCaseService.getById(id);
        if (vo == null) {
            return Result.fail(501, "用例不存在");
        }
        return Result.success(vo);
    }

    /**
     * 新增用例
     */
    @PostMapping
    @Operation(summary = "新增测试用例")
    public Result<TestCase> create(@Valid @RequestBody TestCase testCase) {
        return Result.success(testCaseService.create(testCase));
    }

    /**
     * 更新用例
     */
    @PutMapping
    @Operation(summary = "更新测试用例")
    public Result<TestCase> update(@RequestBody TestCase testCase) {
        return Result.success(testCaseService.update(testCase));
    }

    /**
     * 删除用例
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除测试用例（逻辑删除）")
    public Result<Void> delete(@Parameter(description = "用例ID") @PathVariable Long id) {
        testCaseService.delete(id);
        return Result.success();
    }

    /**
     * Excel批量导入
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Excel批量导入用例", description = "支持重复用例覆盖/跳过")
    public Result<Integer> importExcel(
            @Parameter(description = "Excel文件") @RequestParam("file") MultipartFile file,
            @Parameter(description = "是否覆盖重复用例") @RequestParam(defaultValue = "false") boolean overwrite) {
        try {
            int count = testCaseService.importExcel(file.getInputStream(), overwrite);
            return Result.success("导入成功，共" + count + "条", count);
        } catch (IOException e) {
            return Result.fail(1001, "文件读取失败: " + e.getMessage());
        }
    }

    /**
     * Excel导出
     */
    @PostMapping("/export")
    @Operation(summary = "导出用例到Excel")
    public void export(@RequestBody TestCaseQueryDTO query, HttpServletResponse response) {
        testCaseService.exportExcel(query, response);
    }

    /**
     * 下载导入模板
     */
    @GetMapping("/template")
    @Operation(summary = "下载Excel导入模板")
    public void downloadTemplate(HttpServletResponse response) {
        testCaseService.downloadTemplate(response);
    }
}