package com.test.platform.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.test.platform.common.Result;
import com.test.platform.entity.AiModelConfig;
import com.test.platform.mapper.AiModelConfigMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AI模型配置管理控制器
 * 当前仅支持豆包（火山引擎方舟）
 */
@Slf4j
@RestController
@RequestMapping("/api/ai-model")
@Tag(name = "AI模型配置", description = "大模型配置管理，当前仅支持豆包（火山引擎方舟）")
public class AiModelConfigController {

    @Autowired
    private AiModelConfigMapper aiModelConfigMapper;

    /**
     * 获取所有AI模型配置
     */
    @GetMapping
    @Operation(summary = "获取所有AI模型配置", description = "返回所有已配置的AI模型列表，apiKey字段会自动脱敏")
    public Result<List<AiModelConfig>> list() {
        List<AiModelConfig> list = aiModelConfigMapper.selectList(
                new LambdaQueryWrapper<AiModelConfig>().orderByDesc(AiModelConfig::getCreateTime));
        list.forEach(config -> {
            if (config.getApiKey() != null && config.getApiKey().length() > 8) {
                config.setApiKey(config.getApiKey().substring(0, 4) + "****" +
                        config.getApiKey().substring(config.getApiKey().length() - 4));
            }
        });
        return Result.success(list);
    }

    /**
     * 根据ID查询AI模型配置
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询AI模型配置详情")
    public Result<AiModelConfig> getById(@Parameter(description = "配置ID") @PathVariable Long id) {
        AiModelConfig config = aiModelConfigMapper.selectById(id);
        if (config == null) {
            return Result.fail(500, "AI模型配置不存在");
        }
        if (config.getApiKey() != null && config.getApiKey().length() > 8) {
            config.setApiKey(config.getApiKey().substring(0, 4) + "****" +
                    config.getApiKey().substring(config.getApiKey().length() - 4));
        }
        return Result.success(config);
    }

    /**
     * 新增AI模型配置
     */
    @PostMapping
    @Operation(
        summary = "新增AI模型配置",
        description = "创建新的AI模型配置。modelCode固定为 doubao，apiKey 和 modelParams.model_name 为必填项。\n\n" +
            "📋 字段说明：\n" +
            "- modelCode: 【必填】模型标识，固定值 \"doubao\"\n" +
            "- modelName: 【可选】显示名称，默认 \"豆包大模型\"\n" +
            "- apiUrl: 【可选】API地址，默认 https://ark.cn-beijing.volces.com/api/v3/chat/completions\n" +
            "- apiKey: 【必填】火山引擎方舟 API Key\n" +
            "- modelParams: 【必填】JSON字符串，必须包含 model_name（推理接入点ID）\n" +
            "  - model_name: 推理接入点ID，如 ep-20260616153022-4qglx\n" +
            "  - temperature: 随机性(0~1)，默认0.7\n" +
            "  - max_tokens: 最大输出token数，默认4096\n" +
            "- enableFlag: 【可选】启用标识，1启用 0禁用，默认1"
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
        description = "AI模型配置 JSON",
        required = true,
        content = @io.swagger.v3.oas.annotations.media.Content(
            examples = @io.swagger.v3.oas.annotations.media.ExampleObject(
                name = "豆包配置示例",
                value = "{\"modelCode\":\"doubao\",\"modelName\":\"豆包大模型\",\"apiUrl\":\"https://ark.cn-beijing.volces.com/api/v3/chat/completions\",\"apiKey\":\"ark-xxxxxx\",\"modelParams\":\"{\\\"temperature\\\":0.7,\\\"max_tokens\\\":4096,\\\"model_name\\\":\\\"ep-20260616153022-4qglx\\\"}\",\"enableFlag\":1}"
            )
        )
    )
    public Result<AiModelConfig> create(@RequestBody AiModelConfig config) {
        aiModelConfigMapper.insert(config);
        return Result.success(config);
    }

    /**
     * 更新AI模型配置
     */
    @PutMapping
    @Operation(
        summary = "更新AI模型配置",
        description = "修改已有的AI模型配置，需传入完整的配置对象（包含id）。不需要修改的字段也需要传入原值。"
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
        description = "AI模型配置 JSON（必须包含id）",
        required = true,
        content = @io.swagger.v3.oas.annotations.media.Content(
            examples = @io.swagger.v3.oas.annotations.media.ExampleObject(
                name = "更新示例",
                value = "{\"id\":1,\"modelCode\":\"doubao\",\"modelName\":\"豆包大模型\",\"apiUrl\":\"https://ark.cn-beijing.volces.com/api/v3/chat/completions\",\"apiKey\":\"ark-newkey\",\"modelParams\":\"{\\\"temperature\\\":0.8,\\\"max_tokens\\\":8192,\\\"model_name\\\":\\\"ep-20260616153022-4qglx\\\"}\",\"enableFlag\":1}"
            )
        )
    )
    public Result<AiModelConfig> update(@RequestBody AiModelConfig config) {
        aiModelConfigMapper.updateById(config);
        return Result.success(aiModelConfigMapper.selectById(config.getId()));
    }

    /**
     * 删除AI模型配置
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除AI模型配置（逻辑删除）")
    public Result<Void> delete(@Parameter(description = "配置ID", example = "1") @PathVariable Long id) {
        aiModelConfigMapper.deleteById(id);
        return Result.success();
    }

    /**
     * 切换模型启用状态
     */
    @PutMapping("/{id}/toggle")
    @Operation(summary = "切换模型启用/禁用状态", description = "一键切换AI模型的启用状态，无需传body")
    public Result<AiModelConfig> toggleEnable(@Parameter(description = "配置ID", example = "1") @PathVariable Long id) {
        AiModelConfig config = aiModelConfigMapper.selectById(id);
        if (config == null) {
            return Result.fail(500, "AI模型配置不存在");
        }
        config.setEnableFlag(config.getEnableFlag() == 1 ? 0 : 1);
        aiModelConfigMapper.updateById(config);
        return Result.success(config);
    }
}
