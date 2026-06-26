package com.test.platform.service;

import com.test.platform.entity.ApiDocument;

import java.util.List;
import java.util.Map;

/**
 * AI服务接口 - 策略模式
 * 统一AI服务接口，不同大模型实现此接口
 */
public interface AiService {

    // ==================== 基础能力 ====================

    /**
     * 根据接口文档生成测试用例
     *
     * @param apiDoc 接口文档
     * @param count  生成数量
     * @return 生成的用例JSON数组字符串
     */
    String generateTestCases(ApiDocument apiDoc, int count);

    /**
     * 从原始内容中借助AI提取API接口定义（JSON数组格式）
     * 支持：文本描述、Markdown、Excel导出的文本、cURL命令等非结构化内容
     */
    String extractApiDocs(String rawContent);

    // ==================== RAG增强能力 ====================

    /**
     * RAG增强生成：使用知识库上下文生成更高质量的测试用例
     *
     * @param apiDoc     接口文档
     * @param ragContext  RAG检索到的知识上下文
     * @param count       生成数量（-1表示由AI自动决定）
     * @return 生成的用例JSON数组字符串
     */
    String generateTestCasesWithRag(ApiDocument apiDoc, String ragContext, int count);

    /**
     * 由AI分析接口复杂度，自动决定最优测试用例数量
     * AI会分析：参数数量/类型复杂度/业务场景/风险等级
     *
     * @param apiDoc     接口文档
     * @param ragContext  RAG上下文（可为空）
     * @return AI建议的最优用例数量
     */
    int determineOptimalCount(ApiDocument apiDoc, String ragContext);

    // ==================== AI评估能力 ====================

    /**
     * AI评估执行结果 - 超越简单规则判断，进行语义级质量评估
     * <p>AI将从以下维度评估：</p>
     * <ul>
     *   <li>响应数据是否符合业务语义</li>
     *   <li>是否存在假阳性（状态码200但数据错误）</li>
     *   <li>是否存在假阴性（状态码非200但实际合理）</li>
     *   <li>整体测试用例覆盖度评分</li>
     * </ul>
     *
     * @param apiDoc           原始接口文档
     * @param executionResults  执行结果列表（每条包含请求/响应/断言）
     * @return AI评估结果JSON
     */
    String evaluateExecutionResults(ApiDocument apiDoc, List<Map<String, Object>> executionResults);

    /**
     * 获取模型标识
     */
    String getModelCode();
}