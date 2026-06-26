package com.test.platform.controller;

import com.test.platform.common.Result;
import com.test.platform.entity.SysEnv;
import com.test.platform.service.EnvService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 环境管理控制器
 */
@RestController
@RequestMapping("/api/env")
@Tag(name = "环境管理", description = "多环境配置管理(dev/test/staging)")
public class EnvController {

    @Autowired
    private EnvService envService;

    @GetMapping
    @Operation(summary = "获取所有环境配置")
    public Result<List<SysEnv>> list() {
        return Result.success(envService.listAll());
    }

    @GetMapping("/{envCode}")
    @Operation(summary = "根据环境标识获取配置")
    public Result<SysEnv> getByCode(@Parameter(description = "环境标识(dev/test/staging)") @PathVariable String envCode) {
        return Result.success(envService.getByEnvCode(envCode));
    }

    @PostMapping
    @Operation(summary = "新增环境配置")
    public Result<SysEnv> create(@RequestBody SysEnv env) {
        return Result.success(envService.create(env));
    }

    @PutMapping
    @Operation(summary = "更新环境配置")
    public Result<SysEnv> update(@RequestBody SysEnv env) {
        return Result.success(envService.update(env));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除环境配置")
    public Result<Void> delete(@PathVariable Long id) {
        envService.delete(id);
        return Result.success();
    }
}