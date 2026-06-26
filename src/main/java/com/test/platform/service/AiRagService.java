package com.test.platform.service;

import com.test.platform.entity.ApiDocument;

import java.util.List;
import java.util.Map;

/**
 * RAG知识检索增强服务
 * 在AI生成测试用例前，从数据库中检索相关知识作为上下文增强Prompt
 *
 * <p>检索策略（三级检索）：</p>
 * <ul>
 *   <li>L1-相似接口：同模块/同路径前缀的接口文档</li>
 *   <li>L2-优质用例：历史上通过率高的测试用例模板</li>
 *   <li>L3-执行模式：同类型接口的成功断言模式</li>
 * </ul>
 */
public interface AiRagService {

    /**
     * 为指定接口文档构建RAG上下文
     * 返回格式化的知识文本，可直接拼接到AI Prompt中
     *
     * @param apiDoc 目标接口文档
     * @return RAG上下文文本（Markdown格式，用于增强Prompt）
     */
    String buildRagContext(ApiDocument apiDoc);

    /**
     * 检索相似接口文档（L1检索）
     */
    List<ApiDocument> retrieveSimilarApis(ApiDocument apiDoc, int limit);

    /**
     * 检索历史优质用例模板（L2检索）
     */
    List<Map<String, Object>> retrieveQualityTemplates(ApiDocument apiDoc, int limit);

    /**
     * 检索历史执行模式（L3检索）
     */
    List<Map<String, Object>> retrieveExecutionPatterns(ApiDocument apiDoc, int limit);
}
