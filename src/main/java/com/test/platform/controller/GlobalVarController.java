package com.test.platform.controller;

import com.test.platform.common.Result;
import com.test.platform.entity.SysGlobalVar;
import com.test.platform.service.GlobalVarService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 全局变量管理控制器
 */
@RestController
@RequestMapping("/api/global-var")
@Tag(name = "全局变量管理", description = "公共变量管理，用例中通过${varName}引用")
public class GlobalVarController {

    @Autowired
    private GlobalVarService globalVarService;

    @GetMapping("/{envCode}")
    @Operation(summary = "根据环境获取所有全局变量")
    public Result<List<SysGlobalVar>> listByEnv(@Parameter(description = "环境标识") @PathVariable String envCode) {
        return Result.success(globalVarService.listByEnv(envCode));
    }

    @PostMapping
    @Operation(summary = "新增全局变量")
    public Result<SysGlobalVar> create(@RequestBody SysGlobalVar var) {
        return Result.success(globalVarService.create(var));
    }

    @PutMapping
    @Operation(summary = "更新全局变量")
    public Result<SysGlobalVar> update(@RequestBody SysGlobalVar var) {
        return Result.success(globalVarService.update(var));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除全局变量")
    public Result<Void> delete(@PathVariable Long id) {
        globalVarService.delete(id);
        return Result.success();
    }
}