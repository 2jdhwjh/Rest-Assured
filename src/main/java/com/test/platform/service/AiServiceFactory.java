package com.test.platform.service;

import com.test.platform.common.Constants;
import com.test.platform.entity.AiModelConfig;
import com.test.platform.mapper.AiModelConfigMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AI服务工厂 - 策略模式
 * 当前仅支持豆包模型，后续可扩展其他模型
 */
@Slf4j
@Service
public class AiServiceFactory {

    /**
     * Spring自动注入所有AiService实现
     */
    @Autowired
    private List<AiService> aiServices;

    @Autowired
    private AiModelConfigMapper aiModelConfigMapper;

    /**
     * 根据模型标识获取对应的AI服务
     * 不指定或指定doubao时默认使用豆包
     *
     * @param modelCode 模型标识，不传默认doubao
     * @return AiService实例
     */
    public AiService getAiService(String modelCode) {
        // 默认使用豆包
        String code = (modelCode == null || modelCode.isBlank()) ? Constants.MODEL_DOUBAO : modelCode;

        Map<String, AiService> serviceMap = aiServices.stream()
                .collect(Collectors.toMap(AiService::getModelCode, s -> s));

        // 查找对应服务
        if (serviceMap.containsKey(code)) {
            AiModelConfig config = aiModelConfigMapper.selectByModelCode(code);
            if (config != null && config.getEnableFlag() == 1) {
                return serviceMap.get(code);
            }
        }

        // 兜底：自动选择第一个启用的模型
        for (AiService service : aiServices) {
            AiModelConfig config = aiModelConfigMapper.selectByModelCode(service.getModelCode());
            if (config != null && config.getEnableFlag() == 1) {
                log.info("自动选择模型: {}", service.getModelCode());
                return service;
            }
        }

        throw new RuntimeException("无可用AI模型配置，请先在 /api/ai-model 中配置豆包模型");
    }
}